package com.luxe.companion.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/** False while the shelf's clock covers the screen: pictures under it stand still. */
val LocalAwake = staticCompositionLocalOf { true }

/** Drinks nothing brown runs into: froth, water and the ones made of matcha, cocoa or tea. */
internal fun noCoffee(d: Drink) = d.kind == DrinkKind.FROTH || d.id == "hot_water" || Regex("matcha_(cloud|hot|iced)|cocoa|london").containsMatchIn(d.id) ||
    (d.mine != null && d.mine.base == null)

/** One family of double-walled glasses: a low bowl for espresso, a wide one for cappuccino, tall ones for the rest. */
internal fun sceneDrink(d: Drink): SceneDrink = sceneDrink(glassOf(d), !noCoffee(d))

internal fun sceneDrink(s: GlassSpec, brown: Boolean): SceneDrink {
    val layers = s.layers.map { SceneDrink.Layer(it.f, it.color.toArgb() and 0xFFFFFF, it.ice) }
    fun of(h: Float, ratio: Float, round: Float) = SceneDrink(h, ratio, round, s.hot, brown, layers, s.toppings)
    return when {
        s.vessel == Vessel.CUP -> of(max(.94f, s.h / 44), 1.16f, 1f)
        s.vessel == Vessel.MUG -> of(1.3f, .84f, .55f)
        s.vessel == Vessel.TALL -> of(1.62f, .64f, .3f)
        s.h < 55 -> of(1.12f, .92f, .25f)
        else -> of(1.52f, .72f, .2f)
    }
}

/** Where the glass stands. A phone held upright keeps the words below it, the dock keeps them at its left. */
object Spots {
    /** [foot]: where the words begin on an upright phone, [room]: how much is free above them. On a low phone the cup gives way. */
    fun home(portrait: Boolean, foot: Float = 302f, room: Float = 252f) = { w: Float, h: Float -> if (portrait) Spot(w * .5f, min(290f, foot - 14f), min(min(100f, w * .265f), room * .4f)) else Spot((w + min(w * .55f, 454f)) / 2, h * .655f, h * .275f) }
    fun shot(portrait: Boolean) = { w: Float, h: Float -> if (portrait) Spot(w * .5f, h * .82f, min(h * .27f, w * .36f)) else Spot(w * .72f, h * .84f, h * .29f) }
    /** Once the shot is over the dock has the yield card at the right: the cup stands between it and the words. */
    val done = { w: Float, h: Float -> Spot(w * .535f, h * .84f, h * .27f) }
    fun taste(portrait: Boolean) = if (portrait) { w: Float, h: Float -> Spot(w * .5f, h * .56f, min(h * .19f, w * .36f)) } else shot(false)
}

/**
 * The drink under the machine's spouts, painted like "Buy me a coffee" ([CoffeeScene]): one scene for the first screen and
 * the shot, any drink, light or dark. [fills] and [flow]: how full each layer is during a shot; without them it pours itself
 * once. The web's twin is web/src/screens/brewscene.tsx.
 */
@Composable
fun BrewScene(d: Drink, spot: (Float, Float) -> Spot, modifier: Modifier = Modifier, fills: List<Float>? = null, flow: Boolean = false, hand: CoffeeScene.Hand? = null) {
    val dark = !LocalLuxe.current.isLight
    val calm = rememberCalm()
    val awake = LocalAwake.current
    val density = LocalDensity.current.density
    val now by rememberUpdatedState(fills?.let { SceneLive(it, flow) })
    val live = fills != null
    BoxWithConstraints(modifier.background(Tone.now.ground)) {
        val w = maxWidth.value
        val h = maxHeight.value
        // Off the main thread: the machine and the light behind it are painted once.
        val scene by produceState<CoffeeScene?>(null, w, h, density, dark, d.id, d.mine, live, hand) {
            value = withContext(Dispatchers.Default) {
                CoffeeScene(w, h, density, dark, snow = false, spot = spot(w, h), drink = sceneDrink(d), live = if (live) ({ now ?: SceneLive(emptyList(), false) }) else null, hand = hand)
            }.apply { if (calm) still() }
        }
        val shown by animateFloatAsState(if (scene != null) 1f else 0f, tween(300), label = "scene")
        var frame by remember { mutableLongStateOf(0L) }
        LaunchedEffect(scene, awake) {
            val s = scene ?: return@LaunchedEffect
            if (calm || !awake || ClipView.ON_JVM) return@LaunchedEffect
            var last = 0L
            while (true) withFrameNanos { t ->
                // Steam alone needs no more than some 20 pictures a second: the dock's phone stays cool.
                if (last == 0L) last = t
                else if (s.busy || t - last > 45_000_000L) {
                    s.step(((t - last) / 1e9f).coerceIn(0f, .06f))
                    last = t
                    frame = t
                }
            }
        }
        if (calm) LaunchedEffect(scene, fills, flow) { scene?.still(); frame++ }
        // Tests do not wait for a picture that never stops moving: they get it a few seconds on.
        else if (ClipView.ON_JVM) LaunchedEffect(scene, fills, flow) { scene?.let { s -> repeat(90) { s.step(.05f) } }; frame++ }
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
            frame
            scene?.draw(drawContext.canvas.nativeCanvas)
        }
    }
}
