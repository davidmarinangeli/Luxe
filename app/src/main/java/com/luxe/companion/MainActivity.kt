package com.luxe.companion

import com.luxe.companion.data.Tip
import com.luxe.companion.ui.components.LocalTips
import com.luxe.companion.ui.components.TipLayer
import com.luxe.companion.ui.components.TipPlaces
import com.luxe.companion.ui.screens.CanScreen
import androidx.compose.foundation.isSystemInDarkTheme
import com.luxe.companion.ui.components.Leaving
import com.luxe.companion.ui.components.LocalLeaving
import com.luxe.companion.ui.components.LocalAwake
import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavType
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import com.luxe.companion.ui.components.Out
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luxe.companion.data.Taste
import com.luxe.companion.data.link.Linked
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.kiosk.DockLight
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.AppFrame
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.MenuPill
import com.luxe.companion.ui.components.MenuShrink
import com.luxe.companion.ui.components.Place
import com.luxe.companion.ui.components.ScaleStage
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.GuestScreen
import com.luxe.companion.ui.screens.GuideScreen
import com.luxe.companion.ui.screens.CupScreen
import com.luxe.companion.ui.screens.StartScreen
import com.luxe.companion.ui.screens.KitchenScreen
import com.luxe.companion.ui.screens.UnlockScreen
import com.luxe.companion.ui.screens.CareScreen
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.screens.LogScreen
import com.luxe.companion.ui.screens.DrinksScreen
import com.luxe.companion.data.MenuKind
import com.luxe.companion.ui.screens.MyDrinkScreen
import com.luxe.companion.ui.screens.OnboardingScreen
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.screens.SETUP_DONE_KEY
import com.luxe.companion.ui.screens.SettingsScreen
import com.luxe.companion.ui.screens.SettingsTab
import com.luxe.companion.ui.screens.SupportScreen
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.screens.ShelfScreen
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.appLocaleFor
import com.luxe.companion.ui.theme.numberLocale
import com.luxe.companion.ui.theme.hasMicPermission
import com.luxe.companion.ui.theme.localizedContext
import com.luxe.companion.update.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A refusal faster than this came from the system, not from a person reading the permission dialog. */
private const val MIC_DIALOG_MIN_MS = 400L

/** The canvas the screens are drawn for: the dock lying down, a phone standing up. */
private const val DESIGN_WIDTH_DP = 829f
private const val DESIGN_HEIGHT_DP = 390f
private const val UPRIGHT_WIDTH_DP = 393f


/** The menu's own pages; the rest show one round button to leave them. */
/** How far a screen travels when another takes its place, px. */
private const val STEP = 140

/** Between the first screen and the cups. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.cups() = initialState.destination.route == "cup/{id}" || targetState.destination.route == "cup/{id}"

/** Between two places of the menu nothing slides. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.sideways() = initialState.destination.route !in MENU_ROUTES || targetState.destination.route !in MENU_ROUTES

private val MENU_ROUTES = setOf("", "main", "beans", "beans/new", "log", "care", "care/filter", SETTINGS_ROUTE)
private const val SETTINGS_ROUTE = "settings?tab={tab}&scale={scale}"

/** Default idle duration before shelf mode (dim clock). */
private const val SHELF_AFTER_MS = 10 * 60_000L

/** Default idle duration before screen off. */
private const val SLEEP_AFTER_MS = 12 * 60 * 60_000L

class MainActivity : ComponentActivity() {
    private val vm: LuxeViewModel by viewModels()
    private lateinit var light: DockLight

    private var shelf by mutableStateOf(false)
    private var micGranted by mutableStateOf(false)
    private var system24h by mutableStateOf(true)
    private var forceOnboarding by mutableStateOf(false)
    private var lastTouch = SystemClock.elapsedRealtime()
    private var swallowGesture = false
    private var asleep = false
    private var shelfAfterOverride: Long? = null
    private var sleepAfter = SLEEP_AFTER_MS

    private val micLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        // After two refusals Android answers "no" at once without showing its dialog, and the button would look dead:
        // open the app's page in the phone's settings instead (onResume reads the permission again).
        val dialogShown = SystemClock.elapsedRealtime() - micAskedAt > MIC_DIALOG_MIN_MS
        if (!granted && !dialogShown && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
        }
    }
    private var micAskedAt = 0L

    private fun requestMic() {
        micAskedAt = SystemClock.elapsedRealtime()
        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        micGranted = hasMicPermission(this)
        system24h = android.text.format.DateFormat.is24HourFormat(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        light = DockLight(this)
        // The dock lies on the machine and stays so; any other phone may be held upright.
        if (!Kiosk.isOwner(this)) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
        handleExtras(intent)
        // Something put on the scale is use, like a touch, and wakes the shelf.
        vm.scale.onMoved = {
            lastTouch = SystemClock.elapsedRealtime()
            if (shelf) showShelf(false)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    checkIdle()
                    // Update check every 4 h; silent auto-install only when Device Owner and on the shelf.
                    if (!Edition.PLAY) Updater.tick(this@MainActivity, quiet = shelf && vm.phase != TimerPhase.RUNNING)
                    vm.link.tick(shelf)
                    val wait = shelfAfterOverride ?: (AppPrefs.shelfMinutes(vm.settings.value) * 60_000L)
                    delay(if (wait < 60_000) 1_000 else 5_000)
                }
            }
        }

        setContent {
            // Clamp density by both width and height so 16:9/19:9 phones match the 829×390 dp canvas,
            // ultra-wide 21:9 phones never clip vertically, and tablets stay proportional. Upright, the width counts, and a
            // tablet grows only a little: it shows more instead.
            val base = LocalDensity.current
            val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
            val px = remember(portrait) { resources.displayMetrics.run { widthPixels to heightPixels } }
            val widthPx = maxOf(px.first, px.second)
            val heightPx = minOf(px.first, px.second)
            val designDensity = Density(
                if (portrait) minOf(heightPx / UPRIGHT_WIDTH_DP, base.density * 1.25f) else minOf(widthPx / DESIGN_WIDTH_DP, heightPx / DESIGN_HEIGHT_DP),
                base.fontScale,
            )

            val settings by vm.settings.collectAsState()
            val settingsReady by vm.settingsReady.collectAsState()
            val beans by vm.beans.collectAsState()
            val shots by vm.shots.collectAsState()

            val langCode = AppPrefs.effectiveLang(settings)
            val appLocale = remember(langCode) { appLocaleFor(langCode).also { numberLocale = it } }
            val locCtx = remember(langCode, portrait) { localizedContext(this@MainActivity, langCode) }
            val profile = remember(settings) { AppPrefs.profile(settings) }
            val use24h = AppPrefs.use24HourClock(settings, system24h)

            // Sync keep-screen-on preference live.
            var guideOpen by remember { mutableStateOf(false) }
            // Someone's own phone sleeps as it always does, but never in the middle of a coffee.
            val keepOn = AppPrefs.keepScreenOn(settings) || guideOpen && settings[AppPrefs.PLACE] == AppPrefs.HAND
            LaunchedEffect(keepOn) {
                if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            // A paired scale is waited for as long as the app is in front, whatever screen is open.
            val scaleAddress = settings[LuxeViewModel.SCALE_ADDRESS]
            val scaleDemo = settings[LuxeViewModel.SCALE_DEMO]
            androidx.lifecycle.compose.LifecycleStartEffect(scaleAddress, scaleDemo) {
                vm.scaleListen()
                onStopOrDispose { vm.scaleRest() }
            }

            // Show first-launch onboarding only on truly fresh installs (existing dock upgrades skip it).
            val needsOnboarding = forceOnboarding || (
                settingsReady &&
                    settings[AppPrefs.ONBOARDING_DONE] == null &&
                    settings[SETUP_DONE_KEY] == null &&
                    beans.isEmpty() &&
                    shots.isEmpty()
                )

            CompositionLocalProvider(
                LocalDensity provides designDensity,
                LocalContext provides locCtx,
                LocalConfiguration provides locCtx.resources.configuration,
                // locCtx comes from createConfigurationContext, so it no longer wraps MainActivity;
                // provide the activity owners explicitly so rememberLauncherForActivityResult (PuckScreen) works.
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity,
                LocalAppLocale provides appLocale,
                LocalClock24h provides use24h,
                LocalMachineProfile provides profile,
                LocalMicGranted provides micGranted,
                LocalRequestMic provides ::requestMic,
                LocalPortrait provides portrait,
            ) {
                val nav = rememberNavController()
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route.orEmpty()
                // Where a page belongs decides its material too: satin for the coffee, the care and the settings.
                val place = when {
                    route.startsWith("beans") || route == "log" || route.startsWith("coach/") -> Place.BEANS
                    route.startsWith("care") -> Place.CARE
                    route == SETTINGS_ROUTE || route == "support" || route == "can" -> Place.SETTINGS
                    else -> Place.DRINKS
                }
                LaunchedEffect(route) { guideOpen = route == "guide/{id}" || route.startsWith("puck/") || route == "setup" }
                val satin = place != Place.DRINKS && route != "support"
                val light = when (settings[AppPrefs.THEME]) { "light" -> true; "dark" -> false; else -> !isSystemInDarkTheme() }
            LuxeTheme(light) {
                if (needsOnboarding) {
                    // Someone new has no old version to compare with: nothing is news to them.
                    LaunchedEffect(Unit) { com.luxe.companion.data.ReleaseNotes.all(this@MainActivity, "en").firstOrNull()?.let { vm.put(com.luxe.companion.data.ReleaseNotes.SEEN, it.version) } }
                    Box(Modifier.fillMaxSize().luxeBackground(LocalLuxe.current)) {
                        OnboardingScreen(vm) { forceOnboarding = false }
                    }
                    return@LuxeTheme
                }

                val labels = mapOf(
                    Place.DRINKS to stringResource(R.string.nav_drinks),
                    Place.BEANS to stringResource(R.string.tab_beans),
                    Place.CARE to stringResource(R.string.tab_care),
                    Place.SETTINGS to stringResource(R.string.nav_settings),
                )
                fun home() {
                    nav.popBackStack("main", inclusive = false)
                }
                fun beansRoute() {
                    nav.navigate("beans") { launchSingleTop = true }
                }
                fun logRoute() {
                    nav.navigate("log") { launchSingleTop = true }
                }
                fun settingsRoute(tab: Int = SettingsTab.APP) {
                    nav.navigate("settings?tab=$tab") { launchSingleTop = true }
                }
                fun supportRoute() {
                    nav.navigate("support") { launchSingleTop = true }
                }
                fun openDrink(d: com.luxe.companion.data.machine.Drink) {
                    nav.navigate("guide/${d.id}")
                }

                // Guest / Airbnb mode: the guest home instead of Home, a rail with only the way back, and home after 2 min without a touch.
                val guestOn = com.luxe.companion.data.Guest.isOn(settings)
                val currentRoute by rememberUpdatedState(route)
                LaunchedEffect(guestOn) {
                    if (!guestOn) return@LaunchedEffect
                    home()
                    while (true) {
                        delay(5_000)
                        val idle = SystemClock.elapsedRealtime() - lastTouch
                        if (idle >= com.luxe.companion.data.Guest.IDLE_MS && currentRoute != "main" && vm.phase != TimerPhase.RUNNING) home()
                    }
                }

                val newsUnread = com.luxe.companion.ui.screens.unreadNews(settings) != null
                // The water filter is the only job with a date: two months after it went in.
                val due = buildSet {
                    val filter = settings["care.filter"]?.toLongOrNull()
                    if (filter != null && LocalDate.now().toEpochDay() - filter >= 58) add(Place.CARE)
                    if (Linked.fresh(settings).isNotEmpty()) add(Place.DRINKS)
                    if (settingsReady && newsUnread) add(Place.SETTINGS)
                }
                val shrink = remember { MenuShrink() }
                LaunchedEffect(route) { shrink.small = false }
                // Pictures run from edge to edge; the other pages keep their margins.
                val bleed = route == "guide/{id}" || route == "support" || route == "cup/{id}" || (route == "main" && !guestOn)
                val leaving = remember { Leaving() }
                val tips = remember { TipPlaces() }
                // The menu belongs to its four places. Everything else has the room to itself and one way back (owner, 2026-12-26).
                // A guest has no menu at all: only the host's drinks.
                val pill: (@Composable (Boolean) -> Unit)? = if (guestOn || leaving.back != null || route !in MENU_ROUTES) null else ({ split ->
                    MenuPill(place, labels, due, shrink.small, split, onSecret = { Kiosk.leave(this@MainActivity) }) { p ->
                        home()
                        when (p) {
                            Place.DRINKS -> Unit
                            Place.BEANS -> beansRoute()
                            Place.CARE -> nav.navigate("care") { launchSingleTop = true }
                            Place.SETTINGS -> settingsRoute()
                        }
                    }
                })
                CompositionLocalProvider(LocalAwake provides !shelf, LocalLeaving provides leaving, LocalTips provides tips) {
                Box(Modifier.fillMaxSize()) {
                AppFrame(satin, bleed, WindowInsets.displayCutout.asPaddingValues().let { if (route == "support") PaddingValues(top = it.calculateTopPadding()) else it }, onBack = leaving.back, menu = pill) {
                    NavHost(
                        navController = nav,
                        startDestination = "main",
                        modifier = Modifier.fillMaxSize().nestedScroll(shrink),
                        // One opened comes in from the right, going back leaves that way, a place of the menu only fades.
                        enterTransition = { if (cups()) fadeIn(tween(140)) else if (sideways()) slideInHorizontally(tween(280, easing = Out)) { STEP } + fadeIn(tween(200)) else fadeIn(tween(200)) },
                        // To the cups and back the same cup stands in both: the picture below stays until the new one lies over it.
                        exitTransition = { if (cups()) fadeOut(tween(1, 160)) else if (sideways()) slideOutHorizontally(tween(240, easing = Out)) { -STEP / 2 } + fadeOut(tween(140)) else fadeOut(tween(110)) },
                        popEnterTransition = { if (cups()) androidx.compose.animation.EnterTransition.None else if (sideways()) slideInHorizontally(tween(260, easing = Out)) { -STEP / 2 } + fadeIn(tween(200)) else fadeIn(tween(200)) },
                        popExitTransition = { if (cups()) fadeOut(tween(200)) else if (sideways()) slideOutHorizontally(tween(200, easing = Out)) { STEP } + fadeOut(tween(160)) else fadeOut(tween(110)) },
                    ) {
                        composable("main") {
                            if (guestOn) GuestScreen(vm, onDrink = ::openDrink)
                            else StartScreen(
                                vm, onStart = ::openDrink, onFind = { k -> nav.navigate("drinks/${k?.name ?: "ALL"}") }, onKitchen = { nav.navigate("drinks/KITCHEN") }, onBeans = ::beansRoute,
                                onNewDrink = { nav.navigate("mydrink/new") }, onSetup = { nav.navigate("setup") },
                                onCup = { nav.navigate("cup/${it.id}") { launchSingleTop = true } }, onCan = { nav.navigate("can") },
                            )
                        }
                        composable("cup/{id}") { e ->
                            val d = MachineFacts.drink(e.arguments?.getString("id"))
                            if (d == null) LaunchedEffect(Unit) { home() } else CupScreen(vm, d, onDone = { nav.popBackStack() })
                        }
                        composable("drinks/{kind}") { e ->
                            DrinksScreen(
                                vm, onDrink = ::openDrink, onBack = { nav.popBackStack() },
                                start = MenuKind.entries.firstOrNull { it.name == e.arguments?.getString("kind") }, kitchen = e.arguments?.getString("kind") == "KITCHEN",
                                onNewDrink = { nav.navigate("mydrink/new") },
                                onInventory = { nav.navigate("inventory") { launchSingleTop = true } },
                                onUnlock = { nav.navigate("unlock") { launchSingleTop = true } },
                            )
                        }
                        composable("guide/{id}") { e ->
                            val d = MachineFacts.drink(e.arguments?.getString("id"))
                            if (d == null) LaunchedEffect(Unit) { home() }
                            else GuideScreen(
                                vm, d, onLeave = ::home, onPuck = { after -> nav.navigate("puck/$after") }, onSettings = { settingsRoute(SettingsTab.AI) },
                                onCoach = { shot, taste -> home(); nav.navigate("coach/$shot?taste=${taste.key}") }, onEdit = { x -> nav.navigate("mydrink/${x.id}") },
                                onKitchen = { nav.navigate("drinks/KITCHEN") },
                            )
                        }
                        composable("unlock") {
                            UnlockScreen(vm, onBack = { nav.popBackStack() }, onInventory = { nav.navigate("inventory") { launchSingleTop = true } })
                        }
                        composable("inventory") { KitchenScreen(vm, onBack = { nav.popBackStack() }, onDrinks = { if (!nav.popBackStack("drinks/{kind}", false)) nav.navigate("drinks/KITCHEN") }) }
                        composable("mydrink/{id}") { e ->
                            val id = e.arguments?.getString("id")?.takeIf { it != "new" }
                            MyDrinkScreen(
                                vm, id,
                                onSaved = { saved -> nav.navigate("guide/$saved") { popUpTo("main") } },
                                onCancel = { nav.popBackStack() },
                                onDeleted = { home() },
                            )
                        }
                        composable("beans") {
                            BeansScreen(vm, onDrink = ::openDrink, onShots = ::logRoute)
                        }
                        // A tip, or "What Luxe can do", opens these two where the thing is done.
                        composable("beans/new") { BeansScreen(vm, startIn = "new", onDrink = ::openDrink, onShots = ::logRoute) }
                        composable("care/filter") { CareScreen(vm, onSetup = { nav.navigate("setup") }, startHelp = "filter") }
                        composable("care") {
                            CareScreen(
                                vm,
                                onSetup = { nav.navigate("setup") },
                            )
                        }
                        composable("can") { CanScreen(vm, onBack = { nav.popBackStack() }) { nav.navigate(it) { launchSingleTop = true } } }
                        composable(
                            SETTINGS_ROUTE, arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = SettingsTab.APP }, navArgument("scale") { type = NavType.BoolType; defaultValue = false }),
                        ) { e ->
                            SettingsScreen(
                                vm,
                                onRerunOnboarding = { forceOnboarding = true },
                                onSupport = ::supportRoute,
                                startTab = e.arguments?.getInt("tab") ?: SettingsTab.APP,
                                startScale = e.arguments?.getBoolean("scale") == true, onCan = { nav.navigate("can") },
                            )
                        }
                        composable("support") {
                            SupportScreen(onBack = { nav.popBackStack() }, active = !shelf)
                        }
                        composable("setup") { SetupScreen(vm, onExit = { home() }, onAddBean = { home(); beansRoute() }) }
                        composable(
                            "puck/{after}?shot={shot}",
                            arguments = listOf(navArgument("shot") { type = NavType.StringType; nullable = true; defaultValue = null }),
                        ) { e ->
                            PuckScreen(
                                vm, afterShot = e.arguments?.getString("after") == "true", onContinue = { nav.popBackStack() },
                                forShot = e.arguments?.getString("shot")?.toLongOrNull(), onKey = { settingsRoute(SettingsTab.AI) },
                            )
                        }
                        composable("log") {
                            LogScreen(vm, onShot = { nav.navigate("coach/$it") }, onCoffee = ::beansRoute)
                        }
                        composable(
                            "coach/{shotId}?taste={taste}",
                            arguments = listOf(navArgument("taste") { type = NavType.StringType; nullable = true; defaultValue = null }),
                        ) { e ->
                            val id = e.arguments?.getString("shotId")?.toLongOrNull() ?: -1L
                            CoachScreen(
                                vm, id,
                                onSaved = { home(); logRoute() },
                                onGone = { home(); logRoute() },
                                onPuck = { nav.navigate("puck/true?shot=$id") }, onBack = { if (!nav.popBackStack()) home() },
                                onSupport = ::supportRoute,
                                picked = Taste.of(e.arguments?.getString("taste")),
                            )
                        }
                    }
                }
                // A tip lies over everything but the weighing and the clock.
                TipLayer(tips, quiet = guestOn || shelf || vm.scale.shown != null || vm.phase == TimerPhase.RUNNING, due = { com.luxe.companion.data.Tips.due(vm.tipFacts()) }, onSeen = vm::tipSeen) { t ->
                    when (t) {
                        Tip.BEANS -> nav.navigate("beans/new")
                        Tip.KITCHEN -> nav.navigate("inventory")
                        Tip.SCALE -> nav.navigate("settings?tab=${SettingsTab.APP}&scale=true")
                        Tip.PHONE -> settingsRoute(SettingsTab.PHONES)
                        Tip.FILTER -> nav.navigate("care/filter")
                        else -> Unit
                    }
                }
                // Drawn over the app, so waking returns exactly to the screen that was open.
                if (!guestOn) ScaleStage(vm.scale) { t -> vm.put(LuxeViewModel.taughtKey(t), "1") }
                AnimatedVisibility(shelf, enter = fadeIn(tween(600)), exit = fadeOut(tween(250))) {
                    // A clock left on all night is dark, whatever the pages are.
                    LuxeTheme(false) { ShelfScreen(vm) }
                }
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
        val s = vm.settings.value
        if (!AppPrefs.shelfOn(s)) {
            if (shelf) showShelf(false)
            return
        }
        // A running shot timer is use, even with no touches.
        if (vm.phase == TimerPhase.RUNNING) lastTouch = SystemClock.elapsedRealtime()
        val idle = SystemClock.elapsedRealtime() - lastTouch
        val shelfAfter = shelfAfterOverride ?: (AppPrefs.shelfMinutes(s) * 60_000L)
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
     * `--es lang en|it`; `--es model es501|es601|es701`;
     * `--ei shelf_s 20 --ei sleep_s 60`; `--ez shelf true`.
     */
    private fun handleExtras(i: Intent) {
        if (!Edition.PLAY) i.getStringExtra("gemini_key")?.let { vm.put(GEMINI_KEY, it.trim()) }
        i.getStringExtra("lang")?.let { if (it in listOf("en", "it", "de", "cs", "es", "pt", "fr", "sv", "system")) vm.put(AppPrefs.LANG, it) }
        i.getStringExtra("model")?.let { vm.put(AppPrefs.MODEL, it) }
        if (i.hasExtra("shelf_s")) shelfAfterOverride = i.getIntExtra("shelf_s", 600) * 1000L
        if (i.hasExtra("sleep_s")) sleepAfter = i.getIntExtra("sleep_s", 43_200) * 1000L
        if (i.getBooleanExtra("shelf", false)) {
            val wait = shelfAfterOverride ?: SHELF_AFTER_MS
            lastTouch = SystemClock.elapsedRealtime() - wait
            showShelf(true)
        }
    }

    override fun onStop() {
        super.onStop()
        vm.keepCopy()
    }

    override fun onPause() {
        super.onPause()
        light.stop()
    }

    override fun onResume() {
        super.onResume()
        micGranted = hasMicPermission(this)
        system24h = android.text.format.DateFormat.is24HourFormat(this)
        if (AppPrefs.keepScreenOn(vm.settings.value)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (asleep) {
            asleep = false
            lastTouch = SystemClock.elapsedRealtime()
            showShelf(false)
        }
        light.start()
        // Device owner only (no-op otherwise): re-apply policies and re-enter lock task.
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
