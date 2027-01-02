package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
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
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Category
import com.luxe.companion.ui.components.AppFrame
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.MenuPill
import com.luxe.companion.ui.components.Place
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.GuideScreen
import com.luxe.companion.ui.screens.StartScreen
import com.luxe.companion.ui.screens.CareScreen
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.screens.LogScreen
import com.luxe.companion.ui.screens.DrinksScreen
import com.luxe.companion.data.MenuKind
import com.luxe.companion.ui.screens.MyDrinkScreen
import com.luxe.companion.ui.screens.MyPage
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.screens.ShelfScreen
import com.luxe.companion.ui.theme.LuxeTheme
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** The community recipes added on 2026-12-11 and 2026-12-21, at the third step of their guide. */
private val NEW_RECIPES = listOf(
    "cr_cortado", "cr_marocchino", "cr_mocha", "cr_honey_cinnamon", "cr_caramel_macchiato", "cr_affogato", "cr_shakerato",
    "cr_freddo_cappuccino", "cr_spanish_latte", "cr_oatmeal_cookie", "cr_espresso_tonic", "cr_dirty_chai", "cr_london_fog",
    "cr_cookie_butter", "cr_white_mocha", "cr_pistachio_latte", "cr_dirty_matcha", "cr_proffee", "cr_espresso_martini",
    "cr_maple_latte", "cr_cheesecake_foam", "cr_vietnamese_iced", "cr_salted_caramel_cold", "cr_pumpkin_cream",
    "cr_vanilla_sweet_cold_brew", "cr_lavender_oat", "cr_cinnamon_dolce", "cr_iced_mocha", "cr_flat_white_cafe", "cr_irish_cream",
).map { "g_${it}_2" }

/**
 * Every screen in the app's frame (ground, margins, floating menu) with a lived-in database: two beans, a week of
 * shots, a puck. Only with -Pshots → app/build/shots/{dock,phone}_<screen>.png.
 * "g_<drink>_<n>" is the guide of a drink at step n (from 0); "m301eu_…" the same screen on another machine.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class DockShots : AllScreensShots() {
    @Test fun dock() = everyScreen(portrait = false)
}

/** The same screens on an upright phone (a class of its own, so both run at once). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w393dp-h852dp-port-xhdpi")
class PhoneShots : AllScreensShots() {
    @Test fun phone() = everyScreen(portrait = true)
}

/** The grid on other screens (2026-12-26): a short phone without a notch, a tall one with a camera hole, a short wide one, a notch at the right. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w393dp-h699dp-port-xhdpi")
class ShortShots : AllScreensShots() {
    @Test fun short() = everyScreen(portrait = true, "short", PaddingValues())
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w393dp-h875dp-port-xhdpi")
class TallShots : AllScreensShots() {
    @Test fun tall() = everyScreen(portrait = true, "tall", PaddingValues(top = 36.dp))
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h466dp-land-xhdpi")
class WideShots : AllScreensShots() {
    @Test fun wide() = everyScreen(portrait = false, "wide", PaddingValues())
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class TurnedShots : AllScreensShots() {
    @Test fun turned() = everyScreen(portrait = false, "turned", PaddingValues(end = 32.dp))
}

/** The pictures of a store page (tools/play/frames.mjs puts the words around them): finer, and no coffee or sauce brand in them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w393dp-h852dp-port-xxhdpi")
class StoreShots : AllScreensShots() {
    @Test fun store() { assumeTrue(System.getProperty("luxe.screens") != null); everyScreen(portrait = true, "store_" + (System.getProperty("luxe.lang") ?: "en")) }
}

abstract class AllScreensShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val store = this is StoreShots
    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    protected fun everyScreen(portrait: Boolean, device: String = if (portrait) "phone" else "dock", cut: PaddingValues = if (portrait) PaddingValues(top = 28.dp) else PaddingValues(start = 32.dp)) {
        assumeTrue(out != null)
        System.getProperty("luxe.lang")?.let { org.robolectric.RuntimeEnvironment.setQualifiers("+$it") }
        out!!.mkdirs()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val photo = File(app.filesDir, "puck_all.jpg")
        Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also { b ->
            val cv = Canvas(b)
            cv.drawColor(Color.rgb(60, 60, 62))
            cv.drawCircle(200f, 200f, 170f, Paint().apply { color = Color.rgb(74, 52, 38) })
            photo.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        val dao = LuxeDatabase.get(app).dao()
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val shotId = runBlocking {
            val other = dao.insertBean(BeanEntity(name = if (store) "Brazil Cerrado" else "Lavazza Tierra", roastEpochDay = LocalDate.now().minusDays(60).toEpochDay(), active = false))
            val bean = dao.insertBean(BeanEntity(name = if (store) "Ethiopia Guji" else "Mokador 100% Arabica", roastEpochDay = LocalDate.now().minusDays(24).toEpochDay(), active = true))
            // What the bags say (BeanMeta): one with a roaster + roast level + notes, one with only a roast level.
            // -Pcup=drip: every drink in that cup.
            System.getProperty("luxe.cup")?.let { dao.put(SettingEntity(com.luxe.companion.data.CupChoice.ALL, it)) }
            dao.put(SettingEntity(com.luxe.companion.data.BeanMeta.key(bean), com.luxe.companion.data.BeanMeta(roaster = if (store) "" else "Mokador", roastLevel = com.luxe.companion.data.RoastLevel.MEDIUM, origin = if (store) "" else "Blend", notes = if (store) "" else "Cocoa, hazelnut").toJson()))
            dao.put(SettingEntity(com.luxe.companion.data.BeanMeta.key(other), com.luxe.companion.data.BeanMeta(roaster = if (store) "" else "Lavazza", roastLevel = com.luxe.companion.data.RoastLevel.DARK).toJson()))
            val tastes = listOf("sour", "sour", "balanced", "bitter", "balanced", "balanced", null)
            var last = 0L
            tastes.forEachIndexed { i, t ->
                last = dao.insertShot(
                    ShotEntity(
                        atMillis = now - (tastes.size - i) * day / 2, drinkId = if (i % 3 == 2) "espresso_double" else "espresso_single",
                        beanId = bean, grindUsed = 14 - i / 2, grindRec = 12, strengthDots = 2, brewTemp = "M",
                        seconds = 33.0 + i * 1.7, firstDripSeconds = 13.5, yieldMl = 26.0 + i, taste = t, mainStartS = 10.4,
                    ),
                )
            }
            dao.insertPuck(
                PuckEntity(
                    atMillis = now, shotId = last, stage = "after", path = photo.path,
                    verdict = "Compact puck", checks = "+Dry surface\n!Dirty rim at 3 o'clock", source = "gemini", issue = "ok",
                ),
            )
            listOf("espresso_single" to (13 to 12), "espresso_double" to (11 to 10), "americano_single" to (null to 14)).forEach { (d, g) ->
                g.first?.let { dao.put(SettingEntity("grind.mine.$bean.$d", it.toString())) }
                dao.put(SettingEntity("grind.rec.$bean.$d", g.second.toString()))
            }
            val today = LocalDate.now().toEpochDay()
            dao.put(SettingEntity("care.filter", (today - 40).toString()))
            dao.put(SettingEntity("care.clean", (today - 12).toString()))
            dao.put(SettingEntity("care.hd", "3"))
            // A kitchen: oat milk and a few sauces in, vanilla syrup not (My kitchen's last cells name it).
            listOf("oat", "caramel", "chocolate", "honey", "cinnamon", "cocoa", "cream", "tonic").forEach { dao.put(SettingEntity("inv.$it", "1")) }
            if (!store) {
                dao.put(SettingEntity("inv.oat.note", "Oatly Barista"))
                dao.put(SettingEntity("inv.chocolate.note", "Lindt 70%"))
            }
            // Finished recipe / froth guides for Home's usual five.
            var made: String? = null
            listOf("recipe_cappuccino" to 3, "cr_cortado" to 2, "froth_thick" to 1).forEach { (id, n) ->
                repeat(n) { k -> made = com.luxe.companion.data.Usual.addMade(made, id, now - (k + 1) * day / 3) }
            }
            dao.put(SettingEntity(com.luxe.companion.data.Usual.MADE_KEY, made!!))
            last
        }
        System.getenv("LUXE_PHOTOS")?.let { src ->
            File(src).listFiles()?.forEach { f ->
                val model = f.name.substringBefore('_')
                File(app.filesDir, "photos/$model").apply { mkdirs() }.let { f.copyTo(File(it, f.name), overwrite = true) }
            }
        }
        // The shelf shows the phone's battery.
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(
            android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED).putExtra(android.os.BatteryManager.EXTRA_LEVEL, 76)
                .putExtra(android.os.BatteryManager.EXTRA_SCALE, 100).putExtra(android.os.BatteryManager.EXTRA_PLUGGED, android.os.BatteryManager.BATTERY_PLUGGED_USB),
        )
        val vm = LuxeViewModel(app)
        val single = MachineFacts.drink("espresso_single")!!
        var screen by mutableStateOf("start")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            // Other models: "m301eu_care" is the care screen on an ES301 set to EU/UK (m351us_, m352eu_, m701eu_ …).
            val mini = Regex("^m(301|351|352|501|601|701)(eu|us)_").find(screen)
            val base = if (mini != null) screen.substring(mini.value.length) else screen
            // Mic granted, as on a set-up dock: no "Enable microphone" prompts in the renders.
            androidx.compose.runtime.CompositionLocalProvider(
                com.luxe.companion.ui.theme.LocalMicGranted provides true,
                com.luxe.companion.ui.theme.LocalAppLocale provides com.luxe.companion.ui.theme.appLocaleFor(System.getProperty("luxe.lang") ?: "en").also { com.luxe.companion.ui.theme.numberLocale = it },
                com.luxe.companion.ui.theme.LocalMachineProfile provides com.luxe.companion.data.machine.MachineProfile(
                    when {
                        mini != null -> com.luxe.companion.data.machine.MachineModel.of("es" + mini.groupValues[1])
                        else -> com.luxe.companion.data.machine.MachineModel.ES601
                    },
                    if (mini?.groupValues?.get(2) == "us") com.luxe.companion.data.machine.MachineRegion.US_CA else com.luxe.companion.data.machine.MachineRegion.EU_UK,
                ),
            ) {
            val place = when {
                base == "log" || base.startsWith("beans") || base.startsWith("coach") -> Place.BEANS
                base.startsWith("care") -> Place.CARE
                base.startsWith("settings") || base.startsWith("news") || base == "link_none" || base == "link_phones" -> Place.SETTINGS
                else -> Place.DRINKS
            }
            val satin = place != Place.DRINKS
            val guide = base.startsWith("g_") || base in TIP_GUIDE || base.startsWith("timer") || base == "guest_brew" || base == "guest_recipe"
            val bare = base.startsWith("guest_") || base.startsWith("support") || base.startsWith("onb")
            val labels = mapOf(
                Place.DRINKS to com.luxe.companion.R.string.nav_drinks, Place.BEANS to com.luxe.companion.R.string.tab_beans,
                Place.CARE to com.luxe.companion.R.string.tab_care, Place.SETTINGS to com.luxe.companion.R.string.nav_settings,
            ).mapValues { androidx.compose.ui.res.stringResource(it.value) }
            val leaving = androidx.compose.runtime.remember { com.luxe.companion.ui.components.Leaving() }
            val tips = androidx.compose.runtime.remember { com.luxe.companion.ui.components.TipPlaces() }
            androidx.compose.runtime.CompositionLocalProvider(LocalPortrait provides portrait, com.luxe.companion.ui.components.LocalLeaving provides leaving, com.luxe.companion.ui.components.LocalTips provides tips) {
            LuxeTheme(System.getProperty("luxe.light") == "1") {
                    if (screen == "shelf") LuxeTheme(false) { ShelfScreen(vm) }
                    else AppFrame(
                        satin, bleed = guide || base == "start" || base == "start_nudge" || base.startsWith("tip_") || base.startsWith("cup") || base.startsWith("support") || base.startsWith("onb"),
                        cutout = if (!portrait && base.startsWith("support")) PaddingValues() else cut,
                        onBack = leaving.back,
                        menu = if (bare || guide || leaving.back != null || place == Place.DRINKS && !base.startsWith("start") && !base.startsWith("tip_") && base != "link_home") null else ({ split -> MenuPill(place, labels, setOf(Place.CARE), small = base == "start_scrolled", split) {} }),
                    ) {
                        Box(Modifier.fillMaxSize().then(if (base.startsWith("onb")) Modifier.padding(cut) else Modifier)) {
                            androidx.compose.runtime.key(screen) {
                                if (base.startsWith("g_")) {
                                    val id = base.removePrefix("g_").substringBeforeLast('_')
                                    val d = when (id) { "mine" -> com.luxe.companion.data.machine.MyDrinks.toDrink(MY_LATTE); "iced" -> com.luxe.companion.data.machine.MyDrinks.toDrink(MY_ICED); else -> MachineFacts.drink(id)!! }
                                    GuideScreen(vm, d, {}, startStep = base.substringAfterLast('_').toInt())
                                } else when (base) {
                                    "support", "support_qr", "support_july" -> com.luxe.companion.ui.screens.SupportScreen({}, startQr = screen == "support_qr", snow = screen != "support_july")
                                    "start", "start_scrolled", "start_nudge", "tip_start", "tip_beans", "tip_phone", "tip_filter", "tip_kitchen" -> StartScreen(vm, {}, {}, {}, {}, {})
                                    "cup", "cup_drip", "cup_porcelain" -> com.luxe.companion.ui.screens.CupScreen(vm, single, {}, start = com.luxe.companion.data.Cup.of(base.substringAfter("cup_", "glass")))
                                    "tip_grind" -> GuideScreen(vm, single, {}, startStep = 1)
                                    "timer", "timer_done", "tip_scale", "tip_puck" -> GuideScreen(vm, single, {}, startStep = 5)
                                    "link_none", "link_phones" -> com.luxe.companion.ui.screens.SettingsScreen(vm, {}, startTab = 4)
                                    "settings_0", "settings_1", "settings_2", "settings_3", "settings_5" -> com.luxe.companion.ui.screens.SettingsScreen(vm, {}, startTab = base.last().digitToInt())
                                    "news", "news_update" -> com.luxe.companion.ui.screens.SettingsScreen(vm, {}, startNews = true)
                                    "settings_update" -> com.luxe.companion.ui.screens.SettingsScreen(vm, {})
                                    // The bottom of the app's settings, with a debug recording to share or delete.
                                    "settings_end" -> {
                                        File(app.filesDir, "audio").apply { mkdirs() }.resolve("grind_1.wav").writeText("x")
                                        com.luxe.companion.ui.screens.SettingsScreen(vm, {})
                                    }
                                    "backup", "backup_dock", "backup_found" -> {
                                        com.luxe.companion.ui.screens.PreviewHooks.fakeUrl = "http://192.168.1.42:8765/b/3f9a1c0be27d45a8e1"
                                        androidx.compose.runtime.LaunchedEffect(Unit) {
                                            if (base == "backup_found") vm.backupFound.value = com.luxe.companion.data.Backup.read(vm.backupText())
                                        }
                                        com.luxe.companion.ui.screens.BackupScreen(vm, kiosk = base == "backup_dock") {}
                                    }
                                    "link_share", "link_share_first" -> Box {
                                        MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE)
                                        com.luxe.companion.ui.screens.ShareDrinkSheet(MY_LATTE, if (screen == "link_share_first") null else "David") {}
                                    }
                                    "link_home" -> StartScreen(vm, {}, {}, {}, {}, {})
                                    "link_menu" -> DrinksScreen(vm, {}, {})
                                    "guest_home" -> com.luxe.companion.ui.screens.GuestScreen(vm) {}
                                    "guest_pin" -> com.luxe.companion.ui.screens.GuestScreen(vm, startPin = true) {}
                                    "guest_brew" -> GuideScreen(vm, single, {}, startStep = 1)
                                    "guest_recipe" -> GuideScreen(vm, MachineFacts.drink("recipe_cappuccino")!!, {}, startStep = 6)
                                    "find_cold" -> DrinksScreen(vm, {}, {}, MenuKind.ICED)
                                    "find_espresso" -> DrinksScreen(vm, {}, {}, MenuKind.ESPRESSO)
                                    "find_sweet" -> DrinksScreen(vm, {}, {}, MenuKind.SWEET)
                                    "find_mine" -> DrinksScreen(vm, {}, {}, MenuKind.MINE)
                                    "find_search" -> DrinksScreen(vm, {}, {}, startQuery = "van")
                                    "mine_new" -> MyDrinkScreen(vm, null, {}, {}, {})
                                    "mine_edit" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE)
                                    "mine_coffee" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE, startPage = MyPage.COFFEE)
                                    "mine_milk" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE, startPage = MyPage.MILK)
                                    "mine_glass" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED, startPage = MyPage.GLASS)
                                    "mine_top" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED, startPage = MyPage.TOP)
                                    "mine_top_cream" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED.copy(top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.WHIPPED_CREAM), com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CARAMEL_DRIZZLE))), startPage = MyPage.TOP)
                                    "mine_milk_cold" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_LATTE.copy(froth = null, top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CHOCOLATE_SHAVINGS))), startPage = MyPage.MILK)
                                    "mine_name" -> MyDrinkScreen(vm, null, {}, {}, {}, start = MY_ICED.copy(name = ""), startPage = MyPage.NAME)
                                    "beans" -> BeansScreen(vm) {}
                                    "beans_bag" -> BeansScreen(vm, startIn = "bag") {}
                                    "beans_new" -> BeansScreen(vm, startIn = "new") {}
                                    "beans_added" -> BeansScreen(vm, startIn = "added") {}
                                    "beans_edit" -> BeansScreen(vm, startIn = "edit") {}
                                    "beans_known" -> BeansScreen(vm, startIn = "bag_code") {}
                                    // The bag scanned: label read (fields filled) / no Gemini key (photo only).
                                    "beans_scan", "beans_nokey", "beans_code", "beans_code_unknown" -> {
                                        // After the previous editor's dispose (which clears the scan).
                                        androidx.compose.runtime.LaunchedEffect(base) {
                                            // The barcode: found in Open Food Facts / read but not in there (no Gemini key either way).
                                            vm.bagScan.value = if (base == "beans_code") LuxeViewModel.BagScanUi(
                                                thumb = photo, seq = 1, noKey = true, ean = "8000070025035", code = LuxeViewModel.CodeResult.FOUND,
                                                scan = com.luxe.companion.data.BagScan(name = "Qualità Oro", roaster = "Lavazza", notes = "100% Arabica"),
                                            ) else if (base == "beans_code_unknown") LuxeViewModel.BagScanUi(
                                                thumb = photo, seq = 1, noKey = true, ean = "8000070025035", code = LuxeViewModel.CodeResult.UNKNOWN,
                                            ) else if (base == "beans_scan") LuxeViewModel.BagScanUi(
                                                thumb = photo, seq = 1,
                                                scan = com.luxe.companion.data.BagScan(
                                                    name = "Kiambu AA", roaster = "Torrefazione Rubra", origin = "Kenya",
                                                    roastLevel = com.luxe.companion.data.RoastLevel.LIGHT,
                                                    roastDate = LocalDate.now().minusDays(9), notes = "Blackcurrant, grapefruit",
                                                ),
                                            ) else LuxeViewModel.BagScanUi(thumb = photo, noKey = true, seq = 1)
                                        }
                                        BeansScreen(vm, startIn = "new") {}
                                    }
                                    // "Scan the bag": a phone or an unlocked dock (QR + camera) / the kiosk dock (QR only).
                                    "beans_photo", "beans_photo_dock" -> {
                                        com.luxe.companion.ui.screens.PreviewHooks.forceCamera = screen == "beans_photo"
                                        com.luxe.companion.ui.screens.PreviewHooks.fakeUrl = "http://192.168.1.42:8765/p/3f9a1c0be27d45a8e1"
                                        com.luxe.companion.ui.screens.PreviewHooks.incoming = null
                                        BeansScreen(vm, startIn = "photo") {}
                                    }
                                    "log" -> LogScreen(vm) {}
                                    "coach_ask" -> CoachScreen(vm, shotId, {}, {}, onPuck = {})
                                    "coach" -> CoachScreen(vm, shotId - 1, {}, {}, onPuck = {})
                                    "coach_gem_stream", "coach_gem_agree", "coach_gem_differ", "coach_gem_fail" -> CoachScreen(vm, shotId - 1, {}, {}, onPuck = {})
                                    "coach_bitter", "coach_bitter_differ" -> CoachScreen(vm, shotId - 3, {}, {}, onPuck = {})
                                    "coach_details" -> CoachScreen(vm, shotId - 3, {}, {}, startDetails = true, onPuck = {})
                                    "onb_0", "onb_1", "onb_2" -> com.luxe.companion.ui.screens.OnboardingScreen(vm, base.last().digitToInt()) {}
                                    "onb_lang" -> com.luxe.companion.ui.screens.OnboardingScreen(vm, startLangs = true) {}
                                    "onb_mic" -> androidx.compose.runtime.CompositionLocalProvider(com.luxe.companion.ui.theme.LocalMicGranted provides false) { com.luxe.companion.ui.screens.OnboardingScreen(vm, 2) {} }
                                    "can" -> com.luxe.companion.ui.screens.CanScreen(vm, {}) {}
                                    "care" -> CareScreen(vm)
                                    "care_filter" -> CareScreen(vm, startHelp = "filter")
                                    "care_buy" -> CareScreen(vm, startHelp = "clean", startBuy = true)
                                    "care_clean" -> CareScreen(vm, startHelp = "clean")
                                    "care_wrong" -> CareScreen(vm, startHelp = "wrong")
                                    "care_wrong_coffee" -> CareScreen(vm, startHelp = "wrong:2")
                                    "care_menu" -> CareScreen(vm, startHelp = "menu")
                                    "menu", "menu_end" -> DrinksScreen(vm, {}, {}, kitchen = true)
                                    "menu_all" -> DrinksScreen(vm, {}, {})
                                    "unlock" -> com.luxe.companion.ui.screens.UnlockScreen(vm, {}) {}
                                    "inventory" -> com.luxe.companion.ui.screens.KitchenScreen(vm, {}) {}
                                    "puck", "puck_cam", "puck_after", "puck_receiving", "puck_nokey" -> {
                                        // puck: the dock (no camera here); the others as on a phone with a camera and Wi-Fi.
                                        val phone = screen != "puck"
                                        com.luxe.companion.ui.screens.PreviewHooks.forceCamera = phone
                                        com.luxe.companion.ui.screens.PreviewHooks.fakeUrl = if (phone) "http://192.168.1.42:8765/p/3f9a1c0be27d45a8e1" else null
                                        com.luxe.companion.ui.screens.PreviewHooks.incoming = if (screen == "puck_receiving") "receiving" else null
                                        com.luxe.companion.ui.screens.PreviewHooks.hasKey = screen != "puck_nokey"
                                        PuckScreen(vm, afterShot = screen == "puck_after") {}
                                    }
                                    "setup" -> SetupScreen(emptyMap(), { _, _ -> }, {}, {}, startAt = 3)
                                    "setup_first" -> SetupScreen(emptyMap(), { _, _ -> }, {}, {}, startAt = 0)
                                }
                            }
                        }
                    }
                    if (base.startsWith("tip_")) androidx.compose.runtime.key(screen) { com.luxe.companion.ui.components.TipLayer(
                        tips, quiet = false, due = { listOf(com.luxe.companion.data.Tip.valueOf(screen.removePrefix("tip_").uppercase())) }, onSeen = {}, onGo = {},
                    ) }
                }
            }
            }
        }
        fun settle() {
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            repeat(if (screen.startsWith("support")) 60 else 12) { Thread.sleep(50); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeByFrame() }
            rule.mainClock.advanceTimeBy(2500)
        }
        fun shoot(name: String) {
            settle()
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { view.draw(Canvas(bmp)) }
            File(out, "${device}_$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val screens = listOf(
            "start", "start_scrolled", "start_nudge", "cup", "cup_drip", "cup_porcelain", "find_cold", "find_espresso", "find_sweet", "find_mine", "find_search", "menu", "menu_all", "menu_end", "unlock", "inventory",
            "g_espresso_single_0", "g_espresso_single_1", "g_espresso_single_2", "g_espresso_single_3", "g_espresso_single_4", "g_espresso_single_5", "timer", "timer_done", "g_espresso_single_6",
            "g_recipe_cappuccino_1", "g_recipe_cappuccino_7", "g_recipe_cappuccino_9", "g_mine_0", "g_iced_1", "g_filter_classic_1", "g_froth_thin_1", "g_americano_double_4",
            "mine_new", "mine_edit", "mine_coffee", "mine_milk", "mine_glass", "mine_top", "mine_top_cream", "mine_milk_cold", "mine_name",
            "beans", "beans_bag", "beans_new", "beans_added", "beans_edit", "beans_scan", "beans_nokey", "beans_code", "beans_code_unknown", "beans_known", "beans_photo", "beans_photo_dock",
            "log", "coach_ask", "coach", "coach_gem_stream", "coach_gem_agree", "coach_gem_differ", "coach_gem_fail", "coach_bitter", "coach_bitter_differ", "coach_details",
            "onb_0", "onb_lang", "onb_1", "onb_mic", "onb_2", "can", "tip_start", "tip_grind", "tip_beans", "tip_scale", "tip_puck", "tip_phone", "tip_filter", "care", "care_buy", "care_filter", "care_clean", "care_menu", "care_wrong", "care_wrong_coffee", "settings_0", "settings_1", "settings_2", "settings_3", "settings_5", "settings_end", "backup", "backup_dock", "backup_found", "news", "settings_update", "news_update",
            "puck", "puck_cam", "puck_after", "puck_receiving", "puck_nokey", "setup", "setup_first", "shelf", "support", "support_qr", "support_july",
            "guest_home", "guest_pin", "guest_brew", "guest_recipe", "link_none", "link_phones", "link_share_first", "link_share", "link_home", "link_menu",
        ) + MINI + NEW_RECIPES
        val only = System.getProperty("luxe.screens")?.split(",")?.map { it.trim() }
            // Any step of any drink can be asked for by name.
            for (s in (screens + only.orEmpty().filter { it.startsWith("g_") }).distinct()) {
                if (s == "timer") rule.runOnUiThread { vm.resetTimer() }
                // A newer version is out (the real updater never runs here).
                @Suppress("UNCHECKED_CAST")
                (com.luxe.companion.update.Updater::class.java.getDeclaredField("_state").apply { isAccessible = true }.get(null) as kotlinx.coroutines.flow.MutableStateFlow<com.luxe.companion.update.UpdateState>).let { state ->
                    rule.runOnUiThread {
                        state.value = if (s.endsWith("_update")) com.luxe.companion.update.UpdateState.Available(
                            com.luxe.companion.update.Release(999, "", "<!-- 2027-01-02 -->\n**Something you do not have yet.** What the update would bring.\n\nChanges:\n- a commit", "", 1),
                        ) else com.luxe.companion.update.UpdateState.Idle
                    }
                }
                // Gemini's reading of the coach's shot, in its four states (no network here).
                val reading = ShotReading(
                    agrees = true, reading = "Balanced at 13. Time is in the window and yield is your usual, so change nothing.",
                    causes = listOf(Cause("30.6 s · in the window", false), Cause("yield 31 g", false)),
                    tip = Tip("Warm the cup first. The first sip stays sweeter.", community = false),
                )
                vm.gemPreview = when (s) {
                    "coach_gem_stream" -> GemState.Reading(ShotReading(agrees = true, reading = reading.reading))
                    "coach_gem_agree" -> GemState.Done(reading)
                    "coach_gem_differ" -> GemState.Done(
                        reading.copy(
                            agrees = false, change = Change(Lever.TEMP, "HI"), tip = null,
                            reading = "Balanced but a bit flat for an arabica. More heat brings out aroma without a longer shot.",
                        ),
                    )
                    "coach_gem_fail" -> GemState.Failed("no answer in 45 s")
                    "coach_bitter", "coach_details" -> GemState.Done(
                        ShotReading(
                            agrees = true, reading = "Bitter and slow with a long cup: the tail of the shot is over-extracting.",
                            causes = listOf(Cause("slow flow", true), Cause("long ratio", true)),
                            tip = Tip("Warm the cup first so the shot holds its temperature.", community = false),
                        ),
                    )
                    "coach_bitter_differ" -> GemState.Done(
                        ShotReading(agrees = false, change = Change(Lever.GRIND, "15"), reading = "Slow and bitter: a coarser grind lets it run faster."),
                    )
                    else -> null
                }
                // "Mine" starts empty; from its home with drinks on, three are there.
                if (s == "mine_empty") rule.runOnUiThread {
                    listOf(MY_SHORT, MY_ICED, MY_LATTE).forEach { com.luxe.companion.data.machine.MyDrinks.remove(it.id) }
                }
                if (s == "mine_home") rule.runOnUiThread {
                    listOf(MY_SHORT, MY_ICED, MY_LATTE).forEach { com.luxe.companion.data.machine.MyDrinks.upsert(it) }
                }
                if (only != null && s !in only) continue
                com.luxe.companion.ui.screens.PreviewHooks.nudge = s == "start_nudge"
                if (s.startsWith("link_")) rule.runOnUiThread {
                    val L = com.luxe.companion.data.link.Linked
                    L.offer = com.luxe.companion.data.link.Linked.Offer("https://davidmarinangeli.github.io/Luxe/#pair=q7Zt2mXcV9sKfB4nRw8yLd3HjPa6TeUx", "K7M2 4QPX")
                    L.phones = if (s == "link_none") emptyList() else listOf(
                        com.luxe.companion.data.link.LinkedPhone("a", "iPhone di Sara", 0, added = 2), com.luxe.companion.data.link.LinkedPhone("b", "Pixel di David", 4),
                    )
                    vm.put(L.FRESH, if (s == "link_home" || s == "link_menu") "{\"my_b\":\"iPhone di Sara\"}" else "{}")
                    if (s == "link_home" || s == "link_menu") listOf(MY_SHORT, MY_ICED, MY_LATTE).forEach { com.luxe.companion.data.machine.MyDrinks.upsert(it) }
                }
                rule.runOnUiThread { vm.put(com.luxe.companion.data.Guest.ON, if (s.startsWith("guest_")) "on" else "off") }
                screen = s
                if (s == "settings_end") {
                    settle()
                    rule.onAllNodes(androidx.compose.ui.test.hasScrollAction()).onLast().performTouchInput { repeat(4) { swipeUp() } }
                }
                if (s == "menu_end") {
                    settle()
                    rule.onAllNodes(hasScrollToIndexAction()).onLast().performTouchInput { repeat(4) { if (portrait) swipeUp() else swipeLeft() } }
                }
                // The guide takes a shot for its own once it sees it running.
                if (s.startsWith("timer") || s == "tip_scale" || s == "tip_puck") {
                    settle()
                    rule.runOnUiThread { fakeRunning(vm) }
                    if (s != "timer") { settle(); rule.runOnUiThread { fakeDone(vm) } }
                }
                shoot(s)
            }
    }

    private fun fakeRunning(vm: LuxeViewModel) {
        LuxeViewModel::class.java.getDeclaredMethod("setElapsedS", Double::class.javaPrimitiveType!!).apply { isAccessible = true }.invoke(vm, 22.4)
        LuxeViewModel::class.java.getDeclaredMethod("setPhase", TimerPhase::class.java).apply { isAccessible = true }.invoke(vm, TimerPhase.RUNNING)
    }

    /** A finished 34 s shot without running the ticker (setters are private). */
    private fun fakeDone(vm: LuxeViewModel) {
        fun set(name: String, v: Any?, type: Class<*>) =
            LuxeViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, v)
        set("setPhase", TimerPhase.DONE, TimerPhase::class.java)
        set("setElapsedS", 34.2, Double::class.javaPrimitiveType!!)
        set("setFirstDripS", 14.1, java.lang.Double::class.java)
    }
}

/* ----- the owner's own drinks, as a household would write them down ----- */
private val MY_LATTE = com.luxe.companion.data.machine.MyDrink(
    "my_c", "Vanilla oat latte", "espresso_double", 180, com.luxe.companion.data.machine.Froth.STEAMED,
    plant = true, cup = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.VANILLA_SYRUP, 1)), top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CINNAMON)),
)

/** The Ninja Luxe Café Mini screens that differ from the full-size ones, per model and region. */
/** Tips that speak in the guide. */
private val TIP_GUIDE = setOf("tip_grind", "tip_scale", "tip_puck")

private val MINI = listOf(
    "m301eu_start", "m301eu_care", "m301eu_care_menu", "m301eu_g_filter_classic_1", "m301eu_g_froth_thin_1", "m301eu_g_froth_thin_3", "m301eu_g_espresso_double_1", "m301eu_beans",
    "m601us_start", "m601us_find_espresso", "m601us_beans", "m701eu_start", "m701eu_care", "m701eu_care_menu", "m701eu_beans", "m701eu_g_espresso_single_5", "m501eu_g_espresso_double_4",
    "m301us_g_filter_classic_1", "m352eu_start", "m352eu_care", "m352eu_g_froth_thin_2", "m352eu_g_espresso_single_0", "m351us_care",
)

private val MY_ICED = com.luxe.companion.data.machine.MyDrink(
    "my_b", "Iced caramel latte", "espresso_double", 160, null, ice = true,
    cup = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CARAMEL_SAUCE, 2)), top = listOf(com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.CARAMEL_DRIZZLE), com.luxe.companion.data.machine.Extra(com.luxe.companion.data.machine.ExtraKind.OTHER, text = "a few sea salt flakes")),
)
private val MY_SHORT = com.luxe.companion.data.machine.MyDrink(
    "my_a", "Saturday macchiato", "espresso_single", 40, com.luxe.companion.data.machine.Froth.THICK,
)
