package com.luxe.companion

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.kiosk.DockLight
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.NavRail
import com.luxe.companion.ui.components.Section
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.BrewScreen
import com.luxe.companion.ui.screens.CareScreen
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.screens.RecipeScreen
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.screens.LogScreen
import com.luxe.companion.ui.screens.MainScreen
import com.luxe.companion.ui.screens.ShelfScreen
import com.luxe.companion.ui.screens.SoonScreen
import com.luxe.companion.ui.screens.TimerScreen
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.update.Updater

private const val DESIGN_WIDTH_DP = 829f

/** No touch for this long: shelf mode (dim clock). */
private const val SHELF_AFTER_MS = 10 * 60_000L

/** No touch for this long: screen off. */
private const val SLEEP_AFTER_MS = 12 * 60 * 60_000L

class MainActivity : ComponentActivity() {
    private val vm: LuxeViewModel by viewModels()
    private lateinit var light: DockLight

    private var shelf by mutableStateOf(false)
    private var lastTouch = SystemClock.elapsedRealtime()
    private var swallowGesture = false
    private var asleep = false
    private var shelfAfter = SHELF_AFTER_MS
    private var sleepAfter = SLEEP_AFTER_MS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        light = DockLight(this)
        handleExtras(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    checkIdle()
                    // Update check every 4 h; a downloaded update installs only on the shelf,
                    // never during a shot (the app restarts while installing).
                    Updater.tick(this@MainActivity, quiet = shelf && vm.phase != TimerPhase.RUNNING)
                    delay(if (shelfAfter < 60_000) 1_000 else 5_000)
                }
            }
        }

        setContent {
            // The design canvas is 829 dp wide (2280 px at 440 dpi). The Mi A2 Lite ships at 480 dpi,
            // which would give only 760 dp, so scale density to keep the designed layout on any panel.
            val base = LocalDensity.current
            val widthPx = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
            val designDensity = Density(widthPx / DESIGN_WIDTH_DP, base.fontScale)
            val settings by vm.settings.collectAsState()
            CompositionLocalProvider(LocalDensity provides designDensity) {
            LuxeTheme(light = settings["theme"] == "light") {
                val nav = rememberNavController()
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route.orEmpty()
                val section = when {
                    route == "beans" -> Section.BEANS
                    route == "log" || route.startsWith("coach/") -> Section.LOG
                    route == "care" -> Section.CARE
                    route.startsWith("soon/") -> runCatching {
                        Section.valueOf(entry?.arguments?.getString("section").orEmpty())
                    }.getOrDefault(Section.DRINKS)
                    else -> Section.DRINKS
                }
                val labels = mapOf(
                    Section.DRINKS to stringResource(R.string.nav_drinks),
                    Section.BEANS to stringResource(R.string.nav_beans),
                    Section.LOG to stringResource(R.string.nav_log),
                    Section.CARE to stringResource(R.string.nav_care),
                )
                fun home() {
                    nav.popBackStack("main", inclusive = false)
                }
                fun soon(section: Section, title: String) {
                    nav.navigate("soon/${section.name}/$title") { launchSingleTop = true }
                }
                fun beans() {
                    nav.navigate("beans") { launchSingleTop = true }
                }
                fun log() {
                    nav.navigate("log") { launchSingleTop = true }
                }
                fun openDrink(d: com.luxe.companion.data.machine.Drink) {
                    vm.recipeFor = null
                    if (d.hasBrewGuide) nav.navigate("brew/${d.id}")
                    else nav.navigate("recipe/${d.id}") // recipes, filter, froth and hot-water guides
                }

                // No notch spacer: the rail itself sits on the left edge and keeps its icons
                // above and below the camera notch, so the content gets the width back.
                Box(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .luxeBackground(LocalLuxe.current),
                ) {
                    NavRail(section, labels, onSecret = { Kiosk.leave(this@MainActivity) }) { s ->
                        home()
                        when (s) {
                            Section.DRINKS -> Unit
                            Section.BEANS -> beans()
                            Section.LOG -> log()
                            Section.CARE -> nav.navigate("care") { launchSingleTop = true }
                        }
                    }
                    NavHost(
                        navController = nav,
                        startDestination = "main",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 10.dp, top = 16.dp, end = 20.dp, bottom = 16.dp),
                        enterTransition = { fadeIn(tween(160)) },
                        exitTransition = { fadeOut(tween(90)) },
                        popEnterTransition = { fadeIn(tween(160)) },
                        popExitTransition = { fadeOut(tween(90)) },
                    ) {
                        composable("main") {
                            MainScreen(
                                vm,
                                onDrink = ::openDrink,
                                onBeans = ::beans,
                                onSetup = { nav.navigate("setup") },
                            )
                        }
                        composable("brew/{drinkId}") { e ->
                            val drink = MachineFacts.drink(e.arguments?.getString("drinkId"))
                            if (drink == null) LaunchedEffect(Unit) { home() }
                            else BrewScreen(
                                vm, drink, onStartTimer = { nav.navigate("timer") }, onPuck = { nav.navigate("puck/false") },
                                onRecipe = { nav.popBackStack() },
                            )
                        }
                        composable("beans") {
                            BeansScreen(vm, onDrink = ::openDrink)
                        }
                        composable("timer") {
                            val setup = vm.setup
                            if (setup == null) LaunchedEffect(Unit) { home() }
                            else {
                                // Records the pump while the timer is open (data for mic detection).
                                DisposableEffect(Unit) { vm.startProbe(); onDispose { vm.stopProbe() } }
                                TimerScreen(
                                vm, setup,
                                onPuck = { nav.navigate("puck/${vm.phase == TimerPhase.DONE}") },
                                onTaste = { vm.shotId?.let { nav.navigate("coach/$it") } },
                                onRecipe = {
                                    vm.recipeBack = vm.recipeFor?.id
                                    if (!nav.popBackStack("recipe/{id}", inclusive = false)) home()
                                },
                            )
                            }
                        }
                        composable("care") { CareScreen(vm, onSetup = { nav.navigate("setup") }) }
                        composable("setup") { SetupScreen(vm, onExit = { home() }, onAddBean = { home(); beans() }) }
                        composable("puck/{after}") { e ->
                            PuckScreen(vm, afterShot = e.arguments?.getString("after") == "true", onContinue = { nav.popBackStack() })
                        }
                        composable("recipe/{id}") { e ->
                            val r = MachineFacts.drink(e.arguments?.getString("id"))
                            if (r == null) LaunchedEffect(Unit) { home() }
                            else RecipeScreen(vm, r, onGuide = { b -> nav.navigate("brew/${b.id}") }, onDone = { home() })
                        }
                        composable("log") {
                            LogScreen(vm, onShot = { nav.navigate("coach/$it") })
                        }
                        composable("coach/{shotId}") { e ->
                            val id = e.arguments?.getString("shotId")?.toLongOrNull() ?: -1L
                            CoachScreen(
                                vm, id,
                                onSaved = { home(); log() },
                                onGone = { home(); log() },
                            )
                        }
                        composable("soon/{section}/{title}") { e ->
                            SoonScreen(e.arguments?.getString("title").orEmpty()) { home() }
                        }
                    }
                }
                // Drawn over the app, so waking returns exactly to the screen that was open.
                AnimatedVisibility(shelf, enter = fadeIn(tween(600)), exit = fadeOut(tween(250))) {
                    ShelfScreen(vm)
                }
                }
            }
            }
        }
    }

    /**
     * Every touch counts as use. A touch on the shelf only wakes it: the whole gesture is
     * swallowed so it cannot also press whatever sits underneath.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastTouch = SystemClock.elapsedRealtime()
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && shelf) {
            showShelf(false)
            swallowGesture = true
        }
        if (swallowGesture) {
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) swallowGesture = false
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun checkIdle() {
        // A running shot timer is use, even with no touches.
        if (vm.phase == TimerPhase.RUNNING) lastTouch = SystemClock.elapsedRealtime()
        val idle = SystemClock.elapsedRealtime() - lastTouch
        when {
            idle >= sleepAfter -> if (!asleep) {
                asleep = true
                Kiosk.sleep(this)
            }
            idle >= shelfAfter -> if (!shelf) showShelf(true)
        }
    }

    private fun showShelf(on: Boolean) {
        shelf = on
        light.shelf = on
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExtras(intent)
    }

    /**
     * Development aids (adb shell am start -n com.luxe.companion/.MainActivity …):
     * `--es theme light|dark`; `--ei shelf_s 20 --ei sleep_s 60` shortens the idle timeouts
     * until the process restarts; `--ez shelf true` shows the shelf now.
     */
    private fun handleExtras(i: Intent) {
        i.getStringExtra("gemini_key")?.let { vm.put(GEMINI_KEY, it.trim()) }
        i.getStringExtra("theme")?.let { if (it == "light" || it == "dark") vm.put("theme", it) }
        if (i.hasExtra("shelf_s")) shelfAfter = i.getIntExtra("shelf_s", 600) * 1000L
        if (i.hasExtra("sleep_s")) sleepAfter = i.getIntExtra("sleep_s", 43_200) * 1000L
        if (i.getBooleanExtra("shelf", false)) {
            lastTouch = SystemClock.elapsedRealtime() - shelfAfter
            showShelf(true)
        }
    }

    override fun onPause() {
        super.onPause()
        light.stop()
    }

    override fun onResume() {
        super.onResume()
        // Back from the screen being off (power button / double tap): start fresh on the app.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (asleep) {
            asleep = false
            lastTouch = SystemClock.elapsedRealtime()
            showShelf(false)
        }
        light.start()
        // Device owner only (no-op otherwise): re-apply policies and re-enter lock task,
        // also after the hidden exit once Home brings the app back.
        Kiosk.applyPolicies(this)
        Kiosk.enter(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
