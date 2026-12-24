package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.TimerPhase
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.NavRail
import com.luxe.companion.ui.components.ScaleStage
import com.luxe.companion.ui.components.Section
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.BrewScreen
import com.luxe.companion.ui.screens.RecipeScreen
import com.luxe.companion.ui.screens.SettingsScreen
import com.luxe.companion.ui.screens.TimerScreen
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.NordicLight
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.luxe.companion.scale.ScaleCheck
import com.luxe.companion.scale.ScaleKind
import com.luxe.companion.scale.Timemore
import java.io.File
import java.time.LocalDate

/**
 * The scale on the app's real screens, in Italian, fed the readings a real one would send.
 * Only with -Pshots → app/build/shots/scale_<name>_<theme>.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "it-rIT-w829dp-h393dp-land-xhdpi")
class ScaleScreenShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    private var screen by mutableStateOf("off")
    private var light by mutableStateOf(false)

    private fun settle(ms: Long = 1200) {
        Snapshot.sendApplyNotifications()
        repeat(12) { Thread.sleep(30); shadowOf(Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeByFrame() }
        if (ms > 0) rule.mainClock.advanceTimeBy(ms)
    }

    private fun shot(name: String) {
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bmp)) }
        File(out, "scale_${name}_${if (light) "light" else "dark"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun everyMoment() {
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
            dao.put(SettingEntity(LuxeViewModel.SCALE_ADDRESS, "00:11:22:33:44:55"))
        }
        val vm = LuxeViewModel(app)
        val hub = vm.scale
        val single = MachineFacts.drink("espresso_single")!!
        fun set(name: String, v: Any?, type: Class<*>) =
            LuxeViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, v)
        var clock = 0L
        fun put(from: Double, to: Double, steps: Int, still: Int) = rule.runOnUiThread {
            for (i in 1..steps) hub.read(from + (to - from) * i / steps, false, clock.also { clock += 225 })
            repeat(still) { hub.read(to, true, clock.also { clock += 225 }) }
        }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMicGranted provides true, LocalAppLocale provides java.util.Locale.ITALY) {
                LuxeTheme(light) {
                    Box(Modifier.size(829.dp, 393.dp).luxeBackground(if (light) NordicLight else DarkSteel)) {
                        Row {
                            NavRail(Section.DRINKS, emptyMap()) {}
                            Box(Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                                key(screen) {
                                    when (screen) {
                                        "home" -> com.luxe.companion.ui.screens.MainScreen(vm, {}, {}, {})
                                        "empty" -> BrewScreen(vm, single, {}, {}, startStep = 1)
                                        "dose" -> BrewScreen(vm, single, {}, {}, startStep = 2)
                                        "cup" -> BrewScreen(vm, single, {}, {}, startStep = 6)
                                        "timer", "timer2" -> vm.setup?.let { TimerScreen(vm, it, {}, {}) }
                                        "pour" -> RecipeScreen(vm, MachineFacts.drink("cr_cortado")!!, {}, {}, startStep = 4)
                                        "settings" -> SettingsScreen(vm, {}, {})
                                    }
                                }
                            }
                        }
                        ScaleStage(hub) { vm.put(LuxeViewModel.taughtKey(it), "1") }
                    }
                }
            }
        }
        settle()
        for (l in listOf(false, true)) {
            light = l
            rule.runOnUiThread { hub.pretend(false); vm.scaleForget(); vm.put("scale.taught.cup", ""); vm.put("scale.taught.glass", ""); vm.resetTimer() }
            screen = "home"; settle(3000)
            rule.runOnUiThread { hub.pretend(true) }
            settle(500); shot("01_island")
            settle(3500); shot("02_led")
            screen = "empty"; settle(); shot("03_teach_empty")
            put(0.0, 512.4, 3, 0); settle(500); shot("04_empty_live")
            put(512.4, 512.4, 1, 4); settle(700); shot("05_empty_ok")
            settle(3000); shot("06_empty_row")
            put(512.4, 0.0, 2, 3); settle()
            screen = "dose"; settle(); shot("07_dose_wait")
            put(0.0, 518.6, 3, 0); settle(500); shot("08_dose_live")
            put(518.6, 521.3, 2, 4); settle(700); shot("09_dose_ok")
            settle(3000); shot("10_dose_row")
            put(521.3, 0.0, 2, 3); settle()
            // The empty one is asked for once; without its funnel it is told how to be recognised, then known both ways.
            screen = "empty"; settle(); shot("10_empty_known")
            screen = "dose"; settle(); put(0.0, 481.3, 3, 4); settle(700); shot("10_funnel_on")
            put(481.3, 0.0, 2, 3); put(0.0, 521.3, 3, 4); settle(700); shot("10_funnel_ok"); settle(3000)
            put(521.3, 0.0, 2, 3); settle()
            screen = "cup"; settle()
            screen = "dose"; settle(); put(0.0, 481.4, 3, 4); settle(700); shot("10_funnel_off_known"); settle(3000)
            put(481.4, 0.0, 2, 3); settle()
            screen = "cup"; settle(); shot("11_teach_cup")
            put(0.0, 214.0, 3, 4); settle(4000); shot("12_cup_row")
            fun run(under: Boolean) {
                rule.runOnUiThread {
                    vm.startTimerFor(BrewSetup(single, 13, 12, Strength.TWO, BrewTemp.M))
                    set("setPhase", TimerPhase.RUNNING, TimerPhase::class.java)
                    hub.shotStarted()
                    set("setElapsedS", 25.6, Double::class.javaPrimitiveType!!)
                    set("setFirstDripS", 12.8, java.lang.Double::class.java)
                    set("setMainStartS", 10.4, java.lang.Double::class.java)
                }
                screen = if (under) "timer" else "timer2"; settle()
            }
            // Mostly the scale does not fit under the spouts: the cup is weighed after.
            put(214.0, 0.0, 2, 3)
            run(under = false); shot("13_shot")
            rule.runOnUiThread {
                set("setElapsedS", 33.1, Double::class.javaPrimitiveType!!)
                hub.shotStopped()
                set("setPhase", TimerPhase.DONE, TimerPhase::class.java)
            }
            settle(3000); shot("14_after_ask")
            put(0.0, 248.2, 3, 4); settle(700); shot("14_after_ok")
            settle(3000); shot("14_after_done")
            put(248.2, 0.0, 2, 3); settle()
            put(0.0, 180.0, 2, 4); settle(700); shot("14_other_cup")
            put(180.0, 0.0, 2, 3); settle()
            // Where it does fit, live.
            rule.runOnUiThread { vm.resetTimer() }
            org.junit.Assert.assertNull("every shot asks for its cup", hub.cup.cupG)
            screen = "cup"; settle(); org.junit.Assert.assertTrue("asked again", hub.teaching)
            put(0.0, 214.0, 3, 4); settle(4000)
            run(under = true)
            put(214.0, 235.4, 50, 0); settle(700); shot("13_shot_live")
            put(235.4, 248.2, 20, 5)
            put(248.2, 0.0, 2, 3)
            screen = "pour"; settle(); shot("15_teach_pour")
            put(0.0, 280.0, 3, 3); put(280.0, 313.0, 12, 0); settle(700); shot("16_pour_live")
            put(313.0, 331.0, 6, 4); settle(700); shot("17_pour_ok")
            settle(3000); shot("18_pour_row")
            put(331.0, 0.0, 2, 3)
            screen = "settings"; settle()
            rule.onNodeWithText("App e audio").performClick()
            settle()
            rule.onNode(hasScrollAction() and androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)).performTouchInput { swipeUp(startY = bottom - 5, endY = top + 215) }
            settle(); shot("19_settings_none")
            rule.runOnUiThread { vm.put(LuxeViewModel.SCALE_ADDRESS, "00:11:22:33:44:55") }
            settle(); shot("20_settings_on")
            // Never weighed empty: the number would be a guess, so it asks for the empty one.
            rule.runOnUiThread { vm.scaleForget(); hub.pretend(true) }
            settle(3000)
            screen = "dose"; settle(3000); put(0.0, 530.0, 3, 4); settle(); shot("21_unknown")
            put(530.0, 0.0, 2, 3); settle()
        }
    }

    /** "Does your scale work with Luxe?": every answer it can end with. */
    @Test @Config(qualifiers = "it-rIT-w829dp-h393dp-land-xhdpi") fun theGuide() {
        assumeTrue(out != null)
        out!!.mkdirs()
        guide("")
    }

    /** The longest words. */
    @Test @Config(qualifiers = "fr-rFR-w829dp-h393dp-land-xhdpi") fun theGuideInFrench() {
        assumeTrue(out != null)
        guide("_fr")
    }

    @Test @Config(qualifiers = "de-rDE-w829dp-h393dp-land-xhdpi") fun theGuideInGerman() {
        assumeTrue(out != null)
        guide("_de")
    }

    private fun guide(tag: String) {
        val vm = LuxeViewModel(ApplicationProvider.getApplicationContext())
        val check = ScaleCheck(object : ScaleCheck.Radio {
            override fun scan() = Unit
            override fun connect(address: String) = Unit
            override fun close() = Unit
        })
        // No browser, as on the dock: the report becomes a code.
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        rule.mainClock.autoAdvance = false
        var mail by mutableStateOf("")
        rule.setContent {
            LuxeTheme(light) {
                Box(Modifier.size(829.dp, 393.dp).luxeBackground(if (light) NordicLight else DarkSteel)) {
                    Row {
                        NavRail(Section.DRINKS, emptyMap()) {}
                        Box(Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                            CompositionLocalProvider(LocalAppLocale provides java.util.Locale.ITALY) {
                                key(light) { com.luxe.companion.ui.screens.ScaleGuide(vm, check, mail) {} }
                            }
                        }
                    }
                }
            }
        }
        fun ui(block: () -> Unit) = rule.runOnUiThread(block)
        fun weight(tenths: Int) = byteArrayOf(0xac.toByte(), 5, 0, (tenths shr 8).toByte(), tenths.toByte(), 0, 0xca.toByte(), 1)
        for (l in if (tag.isEmpty()) listOf(false, true) else listOf(false)) {
            light = l
            settle(); shot("30_start$tag")
            ui { check.look() }
            settle(13_000); shot("31_none$tag")
            ui { check.deaf() }; settle(); shot("31_stuck$tag")
            ui { check.look() }
            ui { listOf("LE-Bose QC", "Kitchen Scale", "Mi Smart Band 8", "[TV] Samsung", "MY_SCALE").forEachIndexed { i, n -> check.heard("$i", n, -60) } }
            settle(); shot("32_which$tag")
            ui { check.pick(check.near[1]) }
            settle(); shot("33_trying$tag")
            ui { check.offered("fff0/fff1 8"); check.offered("fff0/fff4 10"); repeat(8) { i -> check.frame("fff0/fff4", ByteArray(10) { (it * i).toByte() }) }; check.waited() }
            settle(); shot("34_other$tag")
            rule.onNodeWithText(rule.activity.getString(com.luxe.companion.R.string.sg_report)).performClick(); settle(); shot("34_report$tag")
            ui { mail = "scales@example.com"; check.look() }; settle()
            ui { check.pick(ScaleCheck.Near("1", "Kitchen Scale")); check.offered("fff0/fff4 10"); repeat(8) { i -> check.frame("fff0/fff4", ByteArray(10) { (it * i).toByte() }) }; check.waited() }
            settle(); shot("34_mail$tag")
            rule.onNodeWithText(rule.activity.getString(com.luxe.companion.R.string.sg_mail)).performClick(); settle(); shot("34_mail_qr$tag")
            ui { mail = ""; check.look() }; settle()
            ui { check.pick(ScaleCheck.Near("1", "TIMEMORE_Dot")); check.lost() }
            settle(); shot("35_dot_refused$tag")
            ui { check.look(); check.pick(ScaleCheck.Near("1", "TIMEMORE_Dot")); repeat(9) { check.frame(ScaleKind.TIMEMORE.channel, Timemore.frame(1, 1, byteArrayOf(0, 0, 8, 92, 0, 0, 0, 0, 0))) } }
            settle(); shot("37_dot$tag")
            ui { check.look(); check.pick(ScaleCheck.Near("1", "Kitchen Scale")); check.lost() }
            settle(); shot("35_refused$tag")
            ui { check.look(); check.pick(ScaleCheck.Near("1", "NSCALE")); check.frame(ScaleKind.HUAJUN.channel, weight(0)) }
            settle(); shot("36_empty$tag")
            ui { check.frame(ScaleKind.HUAJUN.channel, weight(2140)) }
            settle(); shot("37_same$tag")
            ui { check.same(true) }
            settle(); shot("38_works$tag")
            ui { check.leave() }
        }
    }
}
