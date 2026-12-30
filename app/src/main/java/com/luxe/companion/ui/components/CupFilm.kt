package com.luxe.companion.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.luxe.companion.data.Cup
import com.luxe.companion.ui.components.CoffeeScene.Companion.around
import com.luxe.companion.ui.components.CoffeeScene.Companion.lerp
import com.luxe.companion.ui.components.CoffeeScene.Companion.radial
import com.luxe.companion.ui.components.CoffeeScene.Companion.rgb
import com.luxe.companion.ui.components.CoffeeScene.Companion.shade
import com.luxe.companion.ui.components.CoffeeScene.Companion.smooth
import com.luxe.companion.ui.components.CoffeeScene.Companion.solid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** The light that belongs to each cup, on the counter and behind it. */
internal val Cup.glow: Int
    get() = when (this) {
        Cup.GLASS -> 0xE8A054; Cup.CAFE -> 0xE28A3E; Cup.PORCELAIN -> 0xFFE2BE; Cup.STONEWARE -> 0x60A89C; Cup.PAPER -> 0xD6965C; Cup.STEEL -> 0x96B8D4
        Cup.TERRACOTTA -> 0xDE8C42; Cup.RIBBED -> 0xF0D69E; Cup.SPECKLED -> 0xE2C8AC; Cup.FLUTED -> 0xF4E0C2; Cup.TWOTONE -> 0xBA8E80; Cup.DIPPED -> 0xE8BE7A
        Cup.DUSK -> 0x9496EC; Cup.BUBBLE -> 0xEC82BE; Cup.LAGOON -> 0x5CCED2; Cup.DRIP -> 0xD67AAA; Cup.MINT -> 0x96E4B8; Cup.CELADON -> 0x70C492
    }

/** Where a cup is for a moment: its foot and size in dp; [spin]: turned, in radians; [bob]: the coffee's surface, up or down; [ring]: the ring of light, 0 at the foot to 1 over the rim. */
internal class CupPose(val x: Float, val y: Float, val unit: Float, val spin: Float = 0f, val bob: Float = 0f, val ring: Float = 0f)

/**
 * One full cup by itself: standing, or turning round itself. It is painted beside the main thread for a cup of [unit] dp, and whatever is
 * ready is put where the cup is now, so its way through the air stays smooth when the painting does not keep up: on a slow phone the turning
 * cup gets fewer dots until it stands. The web's twin is web/src/cupturn.ts.
 */
internal class CupFilm(val spec: GlassSpec, private val dark: Boolean, private val density: Float, private val unit: Float, scope: CoroutineScope) {
    private val drink = sceneDrink(spec, brown = false)
    val side get() = drink.side
    /** Height and half the rim's width, in units. */
    val high = drink.h
    val half = drink.h * drink.ratio / 2
    private val foot = unit * FOOT
    private val w = unit * (drink.h * drink.ratio * (1 + 2 * drink.side) + .5f)
    private val h = unit * (drink.h + .55f + FOOT)

    private inner class Take(private val r: Float, turns: Boolean) {
        val scene = CoffeeScene(w, h, r, dark, snow = false, spot = Spot(w / 2, h - foot, unit), drink = drink, bare = true, turns = turns).apply { still() }
        // The one on the screen, the one that may still be on its way there, and the one being painted.
        private val pics = Array(if (turns) 3 else 1) { Bitmap.createBitmap(ceil(w * r).toInt(), ceil(h * r).toInt(), Bitmap.Config.ARGB_8888) }
        private var n = 0
        fun paint(spin: Float, bob: Float): Bitmap {
            val b = pics[n++ % pics.size]
            b.eraseColor(0)
            scene.spin = spin; scene.bob = bob
            scene.draw(Canvas(b))
            return b
        }
    }

    private class Shot(val pic: Bitmap, val spin: Float)

    private var still = MutableStateFlow<Bitmap?>(null)
    @Volatile private var last: Shot? = null
    private val wanted = Channel<Pair<Float, Float>>(Channel.CONFLATED)
    private var turning: Take? = null

    init {
        if (ClipView.ON_JVM) still.value = Take(density, false).paint(0f, 0f)
        else {
            scope.launch(Dispatchers.Default) { still.value = Take(density, false).paint(0f, 0f) }
            scope.launch(Dispatchers.Default) { for ((spin, bob) in wanted) shoot(spin, bob) }
        }
    }

    private fun shoot(spin: Float, bob: Float) {
        // No more dots than the small picture of a glaze has, and fewer on a phone that takes too long.
        val take = turning ?: Take(density * min(quality, 190 / (unit * half * density)), true).also { turning = it }
        val t0 = System.nanoTime()
        last = Shot(take.paint(spin, bob), spin)
        val ms = (System.nanoTime() - t0) / 1e6f
        slow = if (ms > 26) slow + 1 else 0
        if (slow > 3 && quality > .4f) { quality *= .75f; slow = 0; turning = null }
    }
    private var slow = 0

    /** It will not turn again. */
    fun close() { wanted.close(); }

    /** Waits until it can be drawn standing. */
    suspend fun ready() { still.first { it != null } }

    /** Its first moments in the air, before it takes off. */
    suspend fun ready(spin: Float) = withContext(Dispatchers.Default) { if (last == null) shoot(spin, 0f) }

    private val at = RectF()
    private val stamp = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** The standing cup's picture and where it lies for [p]: for its reflection. */
    fun standing(): Bitmap? = still.value

    /** Draws the cup at [p]; the canvas is in dp. */
    fun draw(c: Canvas, p: CupPose) {
        val stands = abs(p.spin) < .003f && abs(p.bob) < .004f
        val pic = if (stands) still.value ?: last?.pic else {
            if (ClipView.ON_JVM) shoot(p.spin, p.bob) else wanted.trySend(p.spin to p.bob)
            last?.pic ?: still.value
        } ?: return
        c.drawBitmap(pic, null, box(p), stamp)
        ring(c, p)
    }
    fun box(p: CupPose): RectF { val k = p.unit / unit; return at.apply { set(p.x - w * k / 2, p.y - (h - foot) * k, p.x + w * k / 2, p.y + foot * k) } }

    private fun ring(c: Canvas, p: CupPose) {
        val on = smooth(0f, .1f, p.ring) * (1 - smooth(.86f, 1f, p.ring))
        if (on <= 0) return
        val glow = spec.cup.glow
        val ch = p.unit * high; val hw0 = p.unit * half; val u = lerp(1.03f, -.06f, p.ring); val uu = u.coerceIn(0f, 1f)
        val hw = hw0 * cupOutline(spec.cup, uu, lerp(9f, 3.6f, drink.round)) * 1.015f
        val ry = hw0 * (cupLook(spec.cup)?.deep ?: .13f) * lerp(1f, .62f, uu); val y = p.y - ry * uu * .9f - ch * (1 - u)
        val mode = if (dark) PorterDuffXfermode(PorterDuff.Mode.SCREEN) else null
        c.save(); c.translate(p.x, y + ry * .5f); c.scale(hw * 1.35f, p.unit * .24f)
        c.drawRect(-1f, -1f, 1f, 1f, fill.shade(radial(0f, 0f, 1f, 0f to rgb(glow, .6f * on), .55f to rgb(glow, .2f * on), 1f to rgb(glow, 0f))).apply { xfermode = mode })
        c.restore()
        line.xfermode = mode
        for ((wide, a) in RINGS) for (far in 0..1) {
            fun part(shift: Int, to: Int) = lerp((glow shr shift and 255).toFloat(), to.toFloat(), a).toInt()
            line.solid(Color.argb((a * on * (if (far == 1) .3f else 1f) * 255).toInt(), part(16, 255), part(8, 252), part(0, 244)), max(1f, p.unit * wide))
            c.drawArc(RectF().around(p.x, y, hw, ry), far * 180f, 180f, false, line)
        }
    }

    companion object {
        /** How much of the full number of dots a turning cup gets on this phone; found out while it turns, kept until the app is opened again. */
        @Volatile private var quality = 1f
        /** What the picture has below the cup, in units: its shadow. */
        private const val FOOT = .24f
        private val RINGS = listOf(.055f to .25f, .022f to .7f, .008f to 1f)
    }
}

/** What the first screen hands to the cups and gets back, so that the same cup stands in both. */
internal object CupFlight {
    /** The cup, in dp from the screen's top left, and the drink. */
    class From(val spot: Spot, val drinkId: String, val film: CupFilm, val rig: Bitmap, val w: Float, val rigH: Float)

    var from: From? = null

    /** Paints the first screen's picture with another cup, while that is on its way back; [made] is the picture, used once. */
    var paint: (() -> CoffeeScene)? = null
    var made: CoffeeScene? = null
}
