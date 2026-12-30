package com.luxe.companion.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.audio.Chime
import com.luxe.companion.data.Cup
import com.luxe.companion.data.CupChoice
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.ui.components.ClipView
import com.luxe.companion.ui.components.CoffeeScene.Companion.around
import com.luxe.companion.ui.components.CoffeeScene.Companion.lerp
import com.luxe.companion.ui.components.CoffeeScene.Companion.radial
import com.luxe.companion.ui.components.CoffeeScene.Companion.rgb
import com.luxe.companion.ui.components.CoffeeScene.Companion.shade
import com.luxe.companion.ui.components.CoffeeScene.Companion.smooth
import com.luxe.companion.ui.components.CoffeeScene.Companion.softDot
import com.luxe.companion.ui.components.CoffeeScene.Companion.solid
import com.luxe.companion.ui.components.CoffeeScene.Companion.vertical
import com.luxe.companion.ui.components.CupBox
import com.luxe.companion.ui.components.CupFilm
import com.luxe.companion.ui.components.CupFlight
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Leave
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LocalSidePad
import com.luxe.companion.ui.components.LocalTopPad
import com.luxe.companion.ui.components.Out
import com.luxe.companion.ui.components.PAGE
import com.luxe.companion.ui.components.CupPose
import com.luxe.companion.ui.components.Spot
import com.luxe.companion.ui.components.SteelButton
import com.luxe.companion.ui.components.Tone
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.cupLook
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.glow
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.rememberCalm
import com.luxe.companion.ui.components.sceneDrink
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val FLY = 820f
private const val TAKE = 1500f
private const val LAND = .5f
private const val BACK = 520f
private const val TURN = 1300f
private const val PIf = PI.toFloat()
private const val ROUND = 2 * PIf

/** What the loop reads; times in ms of the frame clock. */
private class Stage(var cup: Cup, var film: CupFilm) {
    class Going(val film: CupFilm, val cup: Cup, val from: Spot, val to: Spot, val at: Float)

    var from: Spot? = null
    var at = -1e9f
    var turned = -1e9f
    var now: Spot? = null
    var going = emptyList<Going>()
    var home = 0f
    var clock = 0f
    var start = 0f
    var down = true
    val tone = FloatArray(3) { (cup.glow shr (16 - it * 8) and 255).toFloat() }
}

/**
 * The cups: every one on its shelf, and the one you are looking at on the counter. Tap one and it comes off the shelf, turns once round
 * itself in the air and lands full, while the other goes back to its place. Using one puts it back under the spouts. The way here is the
 * cup on the first screen, which flies in ([CupFlight]). The web's twin is web/src/screens/cup.tsx.
 */
@Composable
fun CupScreen(vm: LuxeViewModel, d: Drink, onDone: () -> Unit, start: Cup? = null) {
    val portrait = LocalPortrait.current
    val tone = Tone.now
    val dark = !LocalLuxe.current.isLight
    val calm = rememberCalm()
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val flight = remember { CupFlight.from?.takeIf { it.drinkId == d.id } }
    val plain = remember(d.id) { glassOf(d) }
    val was = remember { start ?: plain.cup }
    var cup by remember { mutableStateOf(was) }
    /** The places on the shelves that are empty: the cup on the counter's, and the one still flying back to it. */
    var out by remember { mutableStateOf(setOf(was)) }
    var moving by remember { mutableStateOf(flight != null) }
    var frame by remember { mutableLongStateOf(0L) }
    var words by remember { mutableStateOf<Rect?>(null) }
    val places = remember { mutableStateMapOf<Cup, Rect>() }
    var want by remember { mutableStateOf<Job?>(null) }
    val puff = remember(dark) { softDot(64, if (dark) 0xDEE4EA else 0xFFFFFF, .02f) }

    BoxWithConstraints(Modifier.fillMaxSize().background(tone.ground)) {
        val w = maxWidth.value
        val h = maxHeight.value
        val side = LocalSidePad.current.value
        val over = LocalTopPad.current.value
        val left = if (portrait) 12f else max(PAGE.value, side + 14f)
        val wide = if (portrait) w - 24f else min(w * .4f, 560f).coerceAtLeast(min(372f, w * .5f))
        val cell = wide / 6
        val most = cell * .98f
        val size = remember(cell, plain) { cell / 60 / max(1f, sceneDrink(plain.copy(cup = Cup.GLASS), false).h) }
        // One size for all: the tallest and the widest fit.
        val (high, broad) = remember(plain) { Cup.entries.map { sceneDrink(plain.copy(cup = it), false) }.let { all -> all.maxOf { it.h } to all.maxOf { it.h * it.ratio * (1 + 2 * it.side) } } }
        val rect = words ?: return@BoxWithConstraints Words(portrait, left, wide, cell, size, most, plain, cup, emptySet(), 0f, d, { words = it }, { _, _ -> }, {}, {}, {})
        val here = remember(rect, w, h) {
            if (portrait) { val top = rect.top / density; val up = minOf(h * .36f / high, (top - 84f - over) / (high + .14f), w * .8f / broad); Spot(w / 2, top - 14f - up * .14f, up) }
            else { val right = left + wide + 14f; Spot((right + w) / 2, h * .8f, min(h * .62f / high, (w - right - 30f) / broad)) }
        }
        fun film(k: Cup) = CupFilm(plain.copy(cup = k), dark, density, here.unit, scope)
        val st = remember(here, dark) { Stage(cup, flight?.film?.takeIf { it.spec == plain.copy(cup = cup) } ?: film(cup)) }
        // The one that flew in was painted for the first screen; here it stands bigger.
        LaunchedEffect(st) { val sharp = film(st.cup); sharp.ready(); if (st.film.spec == sharp.spec) st.film = sharp }
        fun place(k: Cup): Spot { val r = places[k]!!; return Spot(r.center.x / density, r.bottom / density - 4f, CupBox(plain.copy(cup = k), size, most).unit) }

        fun spin() { if (st.home > 0 || st.clock - st.at < TAKE || st.clock - st.turned < TURN) return; st.turned = st.clock; vm.chime(Chime.DIAL) }
        fun take(k: Cup) {
            if (st.home > 0) return
            want?.cancel()
            if (k == st.cup) { spin(); return }
            want = scope.launch {
                val next = film(k)
                // It is seen from its first turn on: the shelf keeps it until it can be painted.
                if (!calm) next.ready(-ROUND) else next.ready()
                if (st.home > 0) return@launch
                val at = st.clock
                st.now?.let { st.going += Stage.Going(st.film, st.cup, it, place(st.cup), at) }
                // changed your mind while it flew back: it starts from its place
                st.going = st.going.filter { it.cup != k }
                st.from = place(k); st.cup = k; st.film = next; st.at = at; st.turned = -1e9f; st.down = false
                cup = k
                out = setOf(k) + st.going.map { it.cup }
            }
        }
        fun leave(save: () -> Unit) {
            if (st.home > 0) return
            save()
            if (flight == null || calm) { onDone(); return }
            moving = true
            st.home = st.clock
            scope.launch {
                val made = async(Dispatchers.Default) { CupFlight.paint?.invoke() }
                while (st.clock - st.home < FLY) withFrameNanos { }
                CupFlight.made = made.await()
                onDone()
            }
        }

        LaunchedEffect(st) {
            st.film.ready()
            var t0 = 0L
            var odd = false
            while (true) withFrameNanos { t ->
                if (t0 == 0L) t0 = t
                st.clock = (t - t0) / 1e6f + 1
                // At rest only the steam moves: every second frame is enough for it.
                val rest = st.clock - st.at > TAKE && st.clock - st.turned > TURN && st.clock > FLY && st.home == 0f && st.going.isEmpty()
                if (st.going.any { st.clock - it.at >= BACK }) { st.going = st.going.filter { g -> (st.clock - g.at < BACK).also { if (!it) g.film.close() } }; out = setOf(st.cup) + st.going.map { it.cup } }
                if (moving && st.home == 0f && (st.clock > FLY || calm)) moving = false
                if (!st.down && st.clock - st.at >= TAKE * LAND) { st.down = true; vm.chime(Chime.DIAL); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                odd = !odd
                if (!rest || odd) frame = t
            }
        }

        val fill = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
        val line = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
        val stamp = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
        val oval = remember { RectF() }
        /** Where everything is at this moment: how far the flight from the first screen is, and the cup. */
        fun moment(): Moment {
            val now = st.clock
            val inn = if (calm || flight == null) 1f else smooth(0f, 1f, now / FLY)
            val gone = if (st.home > 0) smooth(0f, 1f, (now - st.home) / FLY) else 0f
            val e = if (flight != null) inn * (1 - gone) else 1f
            val f = flight?.spot
            val base = if (f != null) Spot(lerp(f.x, here.x, e), lerp(f.y, here.y, e), lerp(f.unit, here.unit, e)) else here
            var x = base.x; var y = base.y; var unit = base.unit; var spin = 0f; var bob = 0f; var ring = 0f
            // Off the shelf: up in an arc and a little too near, once round itself, down on the counter, and its light goes up it.
            val from = st.from
            val p = if (calm || from == null) 1f else ((now - st.at) / TAKE).coerceIn(0f, 1f)
            val land = min(1f, p / LAND)
            val after = (p - LAND) * TAKE / 1000
            if (p < 1 && from != null) {
                val go = 1 - (1 - land).pow(2.6f); val arc = sin(PIf * land)
                unit = lerp(from.unit, base.unit, smooth(0f, .8f, land)) * (1 + .1f * arc * smooth(.3f, .8f, land))
                x = lerp(from.x, base.x, go); y = lerp(from.y, base.y, go) - arc * here.unit * (.24f + .2f * smooth(.4f, .9f, land))
                spin = -ROUND * (1 - smooth(0f, .8f, p)).pow(1.5f)
                if (after > 0) { y -= abs(sin(after * 11)) * exp(-after * 9) * here.unit * .05f; bob = sin(after * 16) * .03f * exp(-after * 5); ring = smooth(.02f, .62f, after) }
            }
            val q = (now - st.turned) / TURN
            if (q < 1 && !calm) { spin = -ROUND * (1 - smooth(0f, 1f, q)); y -= sin(PIf * q) * here.unit * .05f; bob = sin(q * 20) * .012f * sin(PIf * q) }
            return Moment(e, base, p, after, CupPose(x, y, unit, spin, bob, ring))
        }

        // The room: a spot on the cup in its own light, the counter it stands on, the machine leaving upwards, and the cup's reflection.
        Canvas(Modifier.fillMaxSize().semantics { }) {
            frame
            val m = moment(); val e = m.e; val c = drawContext.canvas.nativeCanvas
            for (i in 0..2) st.tone[i] += ((st.cup.glow shr (16 - i * 8) and 255) - st.tone[i]) * .07f
            val glow = (st.tone[0].roundToInt() shl 16) or (st.tone[1].roundToInt() shl 8) or st.tone[2].roundToInt()
            c.save(); c.scale(density, density)
            val u = m.base.unit; val cx = m.base.x; val floor = m.base.y; val ground = floor - u * .22f
            c.drawRect(0f, 0f, w, h, fill.shade(
                if (dark) radial(w * .72f, -h * .1f, max(w, h), 0f to rgb(0x30353A), .46f to rgb(0x171A1D), 1f to rgb(0x0C0E10))
                else radial(w * .72f, -h * .1f, max(w, h), 0f to rgb(0xFFFFFF), .48f to rgb(0xECEEF0), 1f to rgb(0xD6DBDF)),
            ))
            if (dark) c.drawRect(0f, 0f, w, h, fill.solid(rgb(0x080A0C, .55f * e)))
            c.drawRect(0f, 0f, w, h, fill.shade(radial(cx, floor - u * .5f, u * lerp(1.7f, 2.5f, e), 0f to rgb(glow, if (dark) .34f else .5f), .5f to rgb(glow, if (dark) .1f else .16f), 1f to rgb(glow, 0f))))
            c.drawRect(0f, ground, w, h, fill.shade(
                if (dark) vertical(ground, h, 0f to rgb(0xFFFFFF, .1f), .12f to rgb(0xFFFFFF, .045f), 1f to rgb(0x000000, .35f))
                else vertical(ground, h, 0f to rgb(0xFFFFFF, .95f), .12f to rgb(0xEEF1F3, .9f), 1f to rgb(0xCAD1D7, .9f)),
            ))
            c.drawRect(0f, ground, w, ground + 1, fill.solid(if (dark) rgb(0xFFFFFF, .22f) else rgb(0x3C4C5A, .2f)))
            // its light on the counter, and the ring that runs out over it when a cup comes down
            val lift = if (m.p < LAND) 1f else max(0f, floor - m.cup.y) / here.unit
            c.save(); c.translate(cx, floor + u * .06f); c.scale(u * 1.5f, u * .2f)
            c.drawRect(-1f, -1f, 1f, 1f, fill.shade(radial(0f, 0f, 1f, 0f to rgb(glow, .4f * e * (1 - smooth(0f, .5f, lift))), 1f to rgb(glow, 0f)))); c.restore()
            if (m.p < 1 && m.after > 0) {
                val k = smooth(0f, .55f, m.after)
                for ((lw, a) in WAVES) c.drawOval(oval.around(cx, floor - u * .05f, u * lerp(.5f, 1.7f, k), u * lerp(.07f, .24f, k)), line.solid(rgb(glow, (1 - k) * .8f * a), max(1f, u * lw * (1 - k * .6f))))
            }
            if (flight != null && e < 1) c.drawBitmap(flight.rig, null, RectF(0f, -flight.rigH * smooth(0f, .8f, e) * 1.05f, flight.w, flight.rigH * (1 - smooth(0f, .8f, e) * 1.05f)), stamp)
            // the polished counter gives it back, faintly
            val pic = st.film.standing()
            if (pic != null && e > .3f && lift < .06f && abs(m.cup.spin) < .003f) reflect(c, st.film, pic, m.cup, (if (dark) .3f else .22f) * smooth(.3f, 1f, e) * (1 - lift / .06f), fill, stamp)
            c.restore()
        }
        // The cup on the counter: a tap turns it round.
        val turn = stringResource(R.string.cup_tap)
        Box(
            Modifier.offset((here.x - here.unit * broad / 2).dp, (here.y - here.unit * high).dp).size((here.unit * broad).dp, (here.unit * high + 16).dp)
                .semantics { contentDescription = turn; onClick { spin(); true } }.pointerInput(st) { detectTapGestures { spin() } },
        )
        val seen by animateFloatAsState(if (moving) 0f else 1f, tween(220), label = "words")
        Words(portrait, left, wide, cell, size, most, plain, cup, out, seen, d, { if (words.let { o -> o == null || abs(o.top - it.top) > 1 || abs(o.right - it.right) > 1 }) words = it }, { k, r -> places[k] = r }, { take(it) }, { leave { vm.pickCup(d.id, cup) } }, { leave { vm.pickCup(null, cup) } })
        // What is in the air lies over the words.
        Canvas(Modifier.fillMaxSize()) {
            frame
            val m = moment(); val c = drawContext.canvas.nativeCanvas
            st.now = Spot(m.cup.x, m.cup.y, m.cup.unit)
            c.save(); c.scale(density, density)
            for (g in st.going) {
                val v = ((st.clock - g.at) / BACK).coerceIn(0f, 1f); val z = smooth(0f, 1f, v)
                g.film.draw(c, CupPose(lerp(g.from.x, g.to.x, z), lerp(g.from.y, g.to.y, z * z * .6f + z * .4f) - sin(PIf * v) * here.unit * .12f, lerp(g.from.unit, g.to.unit, smooth(0f, .85f, v))))
            }
            st.film.draw(c, m.cup)
            if (plain.hot && !calm && m.p >= LAND) {
                val rim = m.cup.y - m.cup.unit * st.film.high; val soft = if (m.p < 1) smooth(LAND, 1f, m.p) else 1f
                stamp.xfermode = if (dark) PorterDuffXfermode(PorterDuff.Mode.SCREEN) else null
                for (i in 0 until 9) {
                    val k = (st.clock / 6400 + i / 9f) % 1f; val z = m.cup.unit * (.2f + k * .5f)
                    stamp.alpha = (sin(k.pow(.6f) * PIf) * (if (dark) .1f else .42f) * soft * 255).toInt().coerceIn(0, 255)
                    val x = m.cup.x + sin(i * 2.6f) * m.cup.unit * st.film.half * .52f + sin(k * 5 + i) * m.cup.unit * .08f * k; val y = rim - k * m.cup.unit * .95f
                    c.drawBitmap(puff, null, oval.apply { set(x - z / 2, y - z, x + z / 2, y + z) }, stamp)
                }
                stamp.alpha = 255; stamp.xfermode = null
            }
            c.restore()
        }
        Leave { leave { } }
    }
}

private class Moment(val e: Float, val base: Spot, val p: Float, val after: Float, val cup: CupPose)
private val WAVES = listOf(.05f to .3f, .014f to 1f)

private fun reflect(c: android.graphics.Canvas, film: CupFilm, pic: Bitmap, p: CupPose, alpha: Float, fill: Paint, stamp: Paint) {
    val box = RectF(film.box(p)); val tall = p.unit * .36f; // the cup or its saucer, not the shadow; a handle further up
    val plate = film.spec.cup == Cup.PORCELAIN; val half = p.unit * film.half * if (plate) 1 + 2 * film.side else 1f; val arch = half * if (plate) .2f else .5f; val top = p.y - p.unit * .01f
    val n = c.saveLayer(box.left, top, box.right, top + tall, fill.apply { shader = null; this.alpha = (alpha * 255).toInt() })
    fill.alpha = 255
    c.save()
    c.clipPath(android.graphics.Path().apply { arcTo(RectF(p.x - half, top, p.x + half, top + arch * 2), 180f, 180f); lineTo(box.right, top + arch); lineTo(box.right, top + tall); lineTo(box.left, top + tall); lineTo(box.left, top + arch); close() })
    c.scale(1f, -1f, 0f, p.y - p.unit * .005f)
    c.drawBitmap(pic, null, box, stamp)
    c.restore()
    c.drawRect(box.left, top, box.right, top + tall, fill.shade(vertical(top, top + tall, 0f to rgb(0), 1f to rgb(0, 0f))).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    fill.xfermode = null
    c.restoreToCount(n)
}

/** The cup's name, the three shelves and what to do with it. */
@Composable
private fun Words(
    portrait: Boolean, left: Float, wide: Float, cell: Float, size: Float, most: Float, plain: com.luxe.companion.ui.components.GlassSpec, cup: Cup, out: Set<Cup>, seen: Float, d: Drink,
    onRoom: (Rect) -> Unit, onPlace: (Cup, Rect) -> Unit, onTake: (Cup) -> Unit, onUse: () -> Unit, onEvery: () -> Unit,
) {
    val tone = Tone.now
    val name: @Composable () -> Unit = {
        AnimatedContent(cup, transitionSpec = { fadeIn(tween(260, 90)) togetherWith fadeOut(tween(90)) }, label = "name") { k ->
            H(stringResource(k.nameRes), 28.sp, Modifier.fillMaxWidth(), color = tone.ink, align = if (portrait) TextAlign.Center else TextAlign.Start, maxLines = 1, minSize = 20.sp)
        }
    }
    val shelves: @Composable (Dp) -> Unit = { high ->
        val inn = remember { Animatable(if (ClipView.ON_JVM) 1f else 0f) }
        LaunchedEffect(seen > 0) { if (seen > 0) inn.animateTo(1f, tween(620)) }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Cup.entries.chunked(6).forEachIndexed { r, some ->
                Row(Modifier.fillMaxWidth().height(high).board()) {
                    some.forEachIndexed { i, k ->
                        val gone = k in out
                        val label = stringResource(k.nameRes)
                        val light by animateFloatAsState(if (gone) 1f else 0f, tween(260), label = "out")
                        Box(
                            Modifier.weight(1f).fillMaxHeight().onGloballyPositioned { onPlace(k, it.boundsInRoot()) }.press { onTake(k) }
                                .semantics { contentDescription = label; selected = k == cup }
                                // A cup that was taken leaves its light on the board.
                                .drawBehind { if (light > 0) scale(1f, .16f, Offset(center.x, this.size.height)) { drawCircle(Brush.radialGradient(listOf(tone.veil.copy(alpha = .42f * light), Color.Transparent), Offset(center.x, this.size.height), this.size.width * .46f), this.size.width * .46f, Offset(center.x, this.size.height)) } },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            DrinkGlass(plain.copy(cup = k), size, Modifier.offset(y = 3.dp).graphicsLayer {
                                val v = Out.transform((inn.value * 1.9f - (r * 6 + i) * .05f).coerceIn(0f, 1f)); alpha = if (gone) 0f else v; translationY = -(1 - v) * 12.dp.toPx()
                            }, max = most)
                        }
                    }
                }
            }
        }
    }
    val every: @Composable (Modifier) -> Unit = { m ->
        Box(m.press(onClick = onEvery).heightIn(min = 44.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Txt(stringResource(R.string.cup_every), size = 16.sp, weight = FontWeight.SemiBold, color = tone.soft, align = TextAlign.Center, maxLines = 2, minSize = 14.sp)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = seen }) {
        val tall = maxHeight.value
        if (portrait) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onGloballyPositioned { onRoom(it.boundsInRoot()) }.padding(bottom = PAGE), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(horizontal = PAGE)) { name() }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.padding(horizontal = 12.dp)) { shelves((tall * .09f).coerceIn(52f, 110f).dp) }
            Spacer(Modifier.height(22.dp))
            SteelButton(stringResource(R.string.cup_use), Modifier.padding(horizontal = PAGE).fillMaxWidth(), big = true, onClick = onUse)
            Spacer(Modifier.height(6.dp))
            every(Modifier)
        } else Column(Modifier.offset(x = left.dp).width(wide.dp).fillMaxHeight().padding(top = 22.dp, bottom = 18.dp).onGloballyPositioned { onRoom(it.boundsInRoot()) }, verticalArrangement = Arrangement.SpaceBetween) {
            name()
            shelves((tall * .17f).coerceIn(56f, 120f).dp)
            // Longer than the shelves in some languages, and free to be: beside it is only the counter.
            Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                SteelButton(stringResource(R.string.cup_use), big = true, onClick = onUse)
                every(Modifier)
            }
        }
    }
}

/** A board under the row, lit along its upper edge. */
@Composable
private fun Modifier.board(): Modifier {
    val pale = LocalLuxe.current.isLight
    val tones = if (pale) listOf(Color.White, Color(0xFFC9CFD4), Color(0xFFA5ADB3)) else listOf(Color(0xFFAEB5BA), Color(0xFF5B6267), Color(0xFF33383C))
    return drawBehind {
        val y = size.height - 1.dp.toPx(); val high = 5.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (pale) .22f else .42f), Color.Transparent), y + high, y + high + 8.dp.toPx()), Offset(3.dp.toPx(), y + high), Size(size.width - 6.dp.toPx(), 8.dp.toPx()))
        drawRoundRect(Brush.verticalGradient(0f to tones[0], .45f to tones[1], 1f to tones[2], startY = y, endY = y + high), Offset(0f, y), Size(size.width, high), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
    }
}
