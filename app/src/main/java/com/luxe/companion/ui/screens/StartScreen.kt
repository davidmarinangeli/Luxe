package com.luxe.companion.ui.screens

import com.luxe.companion.data.Tip
import com.luxe.companion.ui.components.tip
import com.luxe.companion.ui.components.LocalTips
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.luxe.companion.data.Cup
import com.luxe.companion.data.CupNudge
import com.luxe.companion.ui.components.CoffeeScene
import com.luxe.companion.ui.components.CupFilm
import com.luxe.companion.ui.components.CupFlight
import com.luxe.companion.ui.components.LocalAwake
import com.luxe.companion.ui.components.Spot
import com.luxe.companion.ui.components.sceneDrink
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.luxe.companion.ui.components.fadeEnd
import com.luxe.companion.ui.components.fitOneLine
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Usual
import com.luxe.companion.data.link.Linked
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.MenuKind
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.Amber
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.GlassPill
import com.luxe.companion.ui.components.ClipView
import com.luxe.companion.ui.components.Out
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LocalMenuPad
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LocalTopPad
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NewsDot
import com.luxe.companion.ui.components.BrewScene
import com.luxe.companion.ui.components.Spots
import com.luxe.companion.ui.components.Thing
import com.luxe.companion.ui.components.Tone
import com.luxe.companion.ui.components.LocalSidePad
import com.luxe.companion.ui.components.SteelButton
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalMachineProfile

/** A kind's tile shows one or two of its drinks; the last one, every drink. */
private val KINDS = listOf(
    MenuKind.ESPRESSO to listOf("espresso_double", "americano_double"), MenuKind.HOT_MILK to listOf("recipe_cappuccino", "recipe_latte"),
    MenuKind.ICED to listOf("filter_cold_brew"), MenuKind.SWEET to listOf("cr_mocha"),
    MenuKind.FILTER to listOf("filter_classic"), MenuKind.FROTH to listOf("froth_thick"), null to listOf("cr_caramel_macchiato", "cr_matcha_iced"),
)

/** Lying down the row goes on with these: a taste of every kind. */
private val SHELF = listOf(
    "recipe_cappuccino", "recipe_latte", "cr_caramel_macchiato", "filter_cold_brew", "cr_matcha_iced", "cr_cortado", "americano_double",
    "recipe_cafe_au_lait", "cr_brown_sugar", "filter_classic", "cr_mocha", "recipe_hot_cocoa",
)

/**
 * First screen (owner, 2026-12-25): the machine, with your usual under its spouts. A recent one tapped takes its place; Start
 * makes it. On an upright phone every other drink follows below; on the dock it is one tap away ([onFind], null: all of them).
 */
@Composable
fun StartScreen(
    vm: LuxeViewModel, onStart: (Drink) -> Unit, onFind: (MenuKind?) -> Unit, onBeans: () -> Unit, onNewDrink: () -> Unit, onSetup: () -> Unit,
    onCup: (Drink) -> Unit = {}, onKitchen: () -> Unit = {}, onCan: () -> Unit = {}, now: Long = System.currentTimeMillis(),
) {
    val portrait = LocalPortrait.current
    val tone = Tone.now
    val settings by vm.settings.collectAsState()
    val shots by vm.shots.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val p = LocalMachineProfile.current
    val made = settings[Usual.MADE_KEY]
    // Your usual, what you made last, and one of your own. Lying down there is room for a shelf of them: some of every kind to try.
    val row = remember(shots, made, p, MyDrinks.all) {
        (Usual.picks(shots, Usual.parseMade(made), now, p).map { it.drink }.filter { it.kind != DrinkKind.FROTH }.take(if (portrait) 4 else 5) + MyDrinks.all.take(if (portrait) 1 else 3) +
            if (portrait) emptyList() else SHELF.mapNotNull(MachineFacts::drink).filter(p::supports))
            .distinctBy { it.id }.take(if (portrait) 5 else 14)
    }
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    val d = row.firstOrNull { it.id == id } ?: row.firstOrNull() ?: MachineFacts.SINGLE_ESPRESSO
    val news = remember(settings) { Linked.fresh(settings).isNotEmpty() }
    val every = allDrinks()
    val kinds = remember(every) { KINDS.map { (k, ids) -> Triple(k, ids, every.count { k == null || Pantry.kind(it) == k }) }.filter { it.third > 0 } }
    val firstTime = shots.isEmpty() && settings[SETUP_DONE_KEY] == null && !p.isMini

    val hello: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (portrait) Arrangement.SpaceBetween else Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(stringResource(greeting()), size = 16.sp, weight = FontWeight.SemiBold, color = tone.ink, maxLines = 1)
            bean?.let { b ->
                val day = beanDay(b)
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.press(onClick = onBeans).widthIn(max = 230.dp).heightIn(min = 36.dp).clip(shape).background(tone.pill).border(1.dp, tone.veil.copy(alpha = .2f), shape).padding(start = 10.dp, end = 13.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuxeIcon(Icons.Bean, 15.dp, tone.ink)
                    Txt(b.name, size = 14.sp, weight = FontWeight.SemiBold, color = tone.ink, maxLines = 1, minSize = 11.sp)
                }
            }
        }
    }
    val drink: @Composable () -> Unit = {
        // Another drink's name and figures come in one after the other, as its glass does.
        val inn = remember(d.id) { Animatable(if (ClipView.ON_JVM) 1f else 0f) }
        LaunchedEffect(d.id) { inn.animateTo(1f, tween(420, easing = LinearEasing)) }
        fun Modifier.come(k: Int) = graphicsLayer { val v = Out.transform((inn.value * 1.5f - k * .1f).coerceIn(0f, 1f)); alpha = v; translationX = (1 - v) * 18.dp.toPx() }
        H(drinkName(d), if (portrait) 34.sp else 34.sp, Modifier.come(0), color = tone.ink, maxLines = 2, minSize = 24.sp)
        Row(Modifier.padding(top = 9.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(if (portrait) 20.dp else 24.dp)) {
            drinkFacts(d, settings, BrewPrefs.scope(bean)).forEachIndexed { n, (k, v) ->
                Column(Modifier.come(n + 1)) {
                    H(v, 18.sp, color = tone.ink, tabular = true, maxLines = 1)
                    Txt(k, size = 14.sp, color = tone.mute, maxLines = 1)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SteelButton(stringResource(R.string.h2_start), (if (portrait && !firstTime) Modifier.fillMaxWidth() else Modifier.widthIn(min = 176.dp)).tip(Tip.START), icon = Icons.Play, big = true) { onStart(d) }
            // Until the first shot: the way into setting the machine up.
            if (firstTime) GlassPill(stringResource(R.string.ob_home_first), Modifier.widthIn(max = 170.dp), onClick = onSetup)
        }
    }
    val picks: @Composable () -> Unit = {
        row.forEach { x -> PickTile(x, drinkName(x), x.id == d.id) { id = x.id } }
    }
    val all: @Composable () -> Unit = {
        Tile(false, Modifier.tip(Tip.KITCHEN).press { onFind(null) }.size(84.dp, 112.dp)) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                H(every.size.toString(), 28.sp, color = tone.ink, tabular = true, maxLines = 1)
                Txt(stringResource(R.string.h2_all), size = 14.sp, weight = FontWeight.SemiBold, color = tone.soft, align = TextAlign.Center, maxLines = 2, minSize = 11.sp)
            }
            if (news) NewsDot(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }

    var nudge by remember { mutableStateOf(false) }
    if (!portrait) {
        val side = LocalSidePad.current + 8.dp
        Box(Modifier.fillMaxSize().background(tone.ground)) {
            BrewScene(d, Spots.home(false), Modifier.fillMaxSize(), home = true, nudge = nudge)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to tone.ground.copy(alpha = .94f), .08f to tone.ground.copy(alpha = .94f), .34f to tone.ground.copy(alpha = .62f), .52f to Color.Transparent)))
            Column(Modifier.width(370.dp + side).padding(start = side, top = 18.dp)) { hello(); Spacer(Modifier.height(12.dp)); drink() }
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(end = 92.dp).fadeEnd().horizontalScroll(rememberScrollState()).padding(start = side, end = 26.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { picks() }
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)) { all() }
            CupSpot(vm, d, Spots.home(false), Modifier.fillMaxSize(), onCup) { nudge = it }
        }
        return
    }
    val high = LocalConfiguration.current.screenHeightDp.dp
    // The drink, Start and the row of cups are above the menu on every phone: on a low one the picture gives way first.
    val wide = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 32.dp).roundToPx() }
    val name = if (fitOneLine(row.map { drinkName(it) }, wide, 34.sp, 34.sp) == null) 78.dp else 39.dp
    val head = LocalTopPad.current + 50.dp
    val room = (high - LocalMenuPad.current - head - name - 258.dp).coerceIn(150.dp, 252.dp)
    Column(Modifier.fillMaxSize().background(tone.ground).verticalScroll(rememberScrollState())) {
        Box {
            BrewScene(d, Spots.home(true, (head + room).value, room.value), Modifier.fillMaxWidth().height(high), home = true, nudge = nudge)
            Box(Modifier.fillMaxWidth().height(high).background(Brush.verticalGradient(0f to tone.ground.copy(alpha = .92f), .05f to tone.ground.copy(alpha = .88f), .15f to Color.Transparent, .4f to Color.Transparent, .68f to tone.ground, 1f to tone.ground)))
            Column(Modifier.padding(top = LocalTopPad.current + 14.dp)) {
                Column(Modifier.padding(horizontal = 16.dp)) { hello(); Spacer(Modifier.height(room)); drink() }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { picks() }
                H(stringResource(R.string.h2_find), 20.sp, Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp), color = tone.ink)
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KitchenTile(onKitchen)
                    (kinds.map { k -> k as Triple<MenuKind?, List<String>, Int>? } + listOf(null)).chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { k -> if (k != null) KindTile(k.first, k.second.filter { p.supports(MachineFacts.drink(it)!!) }, k.third, news && k.first == null, Modifier.weight(1f)) { onFind(k.first) } else OwnTile(Modifier.weight(1f), onNewDrink) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    // Everything the app can do, for who has looked at every drink.
                    Tile(false, Modifier.press(onClick = onCan).fillMaxWidth().heightIn(min = 56.dp)) {
                        Row(Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            H(stringResource(R.string.can_title), 16.sp, Modifier.weight(1f), color = tone.ink)
                            LuxeIcon(Icons.Chevron, 18.dp, tone.mute)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp + LocalMenuPad.current))
            }
            CupSpot(vm, d, Spots.home(true, (head + room).value, room.value), Modifier.fillMaxWidth().height(high), onCup) { nudge = it }
        }
    }
}

/** The drink has poured itself by then; the words stay long enough to read twice. */
private const val NUDGE_WAIT = 4200L
private const val NUDGE_SAY = 7000L

/**
 * The cup under the spouts is the way to the other cups ([onCup]): a place to tap without a look of its own, over the painted one. Now and
 * then the cup says so itself ([onNudge], [CupNudge]).
 */
@Composable
private fun CupSpot(vm: LuxeViewModel, d: Drink, spot: (Float, Float) -> Spot, modifier: Modifier, onCup: (Drink) -> Unit, onNudge: (Boolean) -> Unit) {
    val tone = Tone.now
    val dark = !LocalLuxe.current.isLight
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val awake = LocalAwake.current
    val tips = LocalTips.current
    var say by remember { mutableStateOf(false) }
    var root by remember { mutableStateOf(Offset.Zero) }
    var busy by remember { mutableStateOf(false) }
    val keep = { v: String -> vm.put(CupNudge.KEY, v) }
    LaunchedEffect(awake) {
        if (!awake || ClipView.ON_JVM) return@LaunchedEffect
        val stored = vm.stored(CupNudge.KEY)
        if (!CupNudge.here.due(stored, keep)) return@LaunchedEffect
        delay(NUDGE_WAIT)
        // One voice at a time: a tip first.
        while (tips?.open != null) delay(500)
        CupNudge.here.said(false, keep)
        try { say = true; tips?.hush = true; onNudge(true); delay(NUDGE_SAY) } finally { say = false; tips?.hush = false; onNudge(false) }
    }
    if (ClipView.ON_JVM && PreviewHooks.nudge) LaunchedEffect(Unit) { say = true; onNudge(true) }
    BoxWithConstraints(modifier.onGloballyPositioned { root = it.positionInRoot() }) {
        val w = maxWidth.value
        val at = spot(w, maxHeight.value)
        val spec = glassOf(d)
        val cup = remember(spec) { sceneDrink(spec, brown = false) }
        val half = at.unit * cup.h * cup.ratio / 2
        val wide = maxOf(half + 16, at.unit * .7f)
        val high = at.unit * maxOf(cup.h + .15f, 1.25f)
        val change = stringResource(R.string.cup_change)
        Box(
            Modifier.offset((at.x - wide).dp, (at.y - high).dp).size((wide * 2).dp, (high + 6).dp).semantics { contentDescription = change }.clickable(remember { MutableInteractionSource() }, null) {
                if (busy) return@clickable
                busy = true
                CupNudge.here.said(true, keep)
                scope.launch {
                    val here = Spot(at.x + root.x / density, at.y + root.y / density, at.unit)
                    val film = CupFilm(spec, dark, density, at.unit, scope)
                    // The machine as it stands, to draw back.
                    val rigH = here.y - maxOf(at.unit * 1.42f, at.unit * cup.h + at.unit * .3f) + at.unit * .1f
                    val rig = withContext(Dispatchers.Default) {
                        Bitmap.createBitmap((w * density).toInt(), (rigH * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
                            CoffeeScene(w, rigH, density, dark, snow = false, spot = here, drink = cup, rig = true).draw(android.graphics.Canvas(it))
                        }
                    }
                    film.ready()
                    CupFlight.from = CupFlight.From(here, d.id, film, rig, w, rigH)
                    onCup(d)
                    delay(600)
                    busy = false
                }
            },
        )
        // A saucer reaches out at both sides, a handle only at the other one.
        val edge = at.x - half * (if (spec.cup == Cup.PORCELAIN) 1 + 2 * cup.side else 1f) - 16
        val room = minOf(150f, edge - 16)
        AnimatedVisibility(say, Modifier.offset((edge - room).dp, 0.dp).width(room.dp).height((at.y - at.unit * .3f).dp), enter = fadeIn(tween(500)) + slideInHorizontally(tween(500, easing = Out)) { 24 }, exit = fadeOut(tween(700))) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Txt(stringResource(R.string.cup_nudge), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, size = 16.sp, weight = FontWeight.SemiBold, color = tone.soft, align = TextAlign.End, lineHeight = 20.sp, maxLines = 4)
            }
        }
    }
}

/** Smoked glass with a warm edge below, where the light of the shelf catches it. */
@Composable
private fun Tile(on: Boolean, modifier: Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val tone = Tone.now
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.clip(shape).background(Brush.verticalGradient(listOf(tone.tileA, tone.tileB)))
            .background(Brush.verticalGradient(.82f to Color.Transparent, 1f to Amber.copy(alpha = .16f)))
            .border(if (on) 2.dp else 1.dp, if (on) tone.ink.copy(alpha = .85f) else tone.veil.copy(alpha = .14f), shape), content = content,
    )
}

@Composable
private fun PickTile(d: Drink, name: String, on: Boolean, onClick: () -> Unit) {
    val portrait = LocalPortrait.current
    val tone = Tone.now
    Tile(on, Modifier.press(onClick = onClick).semantics { selected = on }.size(if (portrait) 92.dp else 84.dp, if (portrait) 118.dp else 112.dp)) {
        Column(Modifier.fillMaxSize().padding(start = 5.dp, end = 5.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
            val spec = glassOf(d)
            DrinkGlass(spec, if (portrait) .82f else .66f, max = if (portrait) 84f else 76f)
            Box(Modifier.padding(top = 6.dp).height(33.dp), contentAlignment = Alignment.Center) {
                Txt(name, size = 14.sp, lineHeight = 16.sp, weight = FontWeight.SemiBold, color = if (on) tone.ink else tone.soft, align = TextAlign.Center, maxLines = if (' ' in name) 2 else 1, minSize = 11.sp)
            }
        }
    }
}

/** The way into My kitchen, first and as wide as the page: the drinks come from what one has. */
@Composable
private fun KitchenTile(onClick: () -> Unit) {
    val tone = Tone.now
    Tile(false, Modifier.tip(Tip.KITCHEN).press(onClick = onClick).fillMaxWidth().height(104.dp)) {
        BoxWithConstraints {
            // A narrow phone gives the words the room of one thing.
            val some = listOfNotNull(Ingredient.OAT_MILK, Ingredient.VANILLA, Ingredient.CHOCOLATE.takeIf { maxWidth >= 350.dp }, Ingredient.MATCHA)
            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    H(stringResource(R.string.inv_title), 16.sp, color = tone.ink, maxLines = 2)
                    Txt(stringResource(R.string.kit_tile), size = 14.sp, lineHeight = 18.sp, color = tone.mute, maxLines = 3)
                }
                Row(Modifier.align(Alignment.Bottom).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) { some.forEach { Thing(it, 76.dp) } }
            }
        }
    }
}

@Composable
private fun KindTile(c: MenuKind?, drinks: List<String>, count: Int, news: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tone = Tone.now
    Tile(false, modifier.press(onClick = onClick).height(138.dp)) {
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            drinks.forEach { id -> val s = glassOf(MachineFacts.drink(id)!!); DrinkGlass(s, max = 72f) }
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            H(stringResource(c?.nameRes ?: R.string.h2_all), 16.sp, Modifier.weight(1f), color = tone.ink, maxLines = 1, minSize = 12.sp)
            if (news) NewsDot(Modifier.offset(y = (-5).dp)) else Txt(count.toString(), size = 14.sp, color = tone.mute)
        }
    }
}

@Composable
private fun OwnTile(modifier: Modifier, onClick: () -> Unit) = Tile(false, modifier.press(onClick = onClick).height(138.dp)) {
    val tone = Tone.now
    LuxeIcon(Icons.Plus, 26.dp, tone.amber, Modifier.align(Alignment.Center).offset(y = (-14).dp))
    H(stringResource(R.string.h2_own), 16.sp, Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 12.dp), color = tone.ink, maxLines = 1, minSize = 12.sp)
}
