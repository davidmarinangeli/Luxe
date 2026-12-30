package com.luxe.companion.ui.components

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.luxe.companion.data.Cup
import java.time.LocalDate
import java.time.Month
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Snow falls from December to February. */
fun isSnowSeason(day: LocalDate = LocalDate.now()): Boolean =
    day.month == Month.DECEMBER || day.month == Month.JANUARY || day.month == Month.FEBRUARY

/** Where the cup stands on a [w] × [h] dp screen, all in dp. The words end above [horizon], the button starts on it. */
class CupPlace(w: Float, h: Float, snow: Boolean) {
    private val upright = h > w

    /** Upright the words are under the cup; this is their top. */
    val wordsTop = if (upright) h - 340f else 0f
    val cupH = if (upright) min(wordsTop * .259f, w * .37f) else min(h * .275f, w * .135f)
    val x = if (upright) w / 2 else w * .745f
    val y = if (upright) wordsTop * .8525f else h * .87f

    /** Where the coffee leaves the two spouts. */
    val spoutY = y - cupH * 1.42f
    val horizon = y - cupH * .426f

    /** The far edge of the snow, or of the counter. */
    val ground = if (snow) horizon else y - cupH * .22f
}

/** Where a drink stands ([x], [y] its foot) and the height of an espresso glass there, which the machine is drawn from; dp. */
class Spot(val x: Float, val y: Float, val unit: Float)

/**
 * Any drink instead of the espresso. [h]: its height in espresso glasses; [ratio]: its rim's width in heights of the glass;
 * [round]: 0 (straight walls) to 1 (a bowl); [brown]: coffee runs into it. Its layers bottom up; [cup]: what it is served in.
 */
class SceneDrink(val h: Float, val ratio: Float, val round: Float, val hot: Boolean, val brown: Boolean, val layers: List<Layer>, val tops: List<Topping> = emptyList(), val cup: Cup = Cup.GLASS) {
    /** What stands out at each side of it, a handle or a saucer, in widths of the cup. */
    val side get() = cupLook(cup)?.side ?: 0f

    class Layer(val f: Float, val color: Int, val ice: Boolean)
}

/** How full each layer should be now, and whether coffee is running. */
class SceneLive(val fills: List<Float>, val flow: Boolean)

/**
 * The "Buy me a coffee" scene: a shot pours into a cup standing in the snow, or on the counter outside the winter.
 * With a [drink] it is the machine and the glass of the first screen and the guide ([BrewScene]).
 * The web draws the same scene in web/src/coffeescene.ts. Everything is in dp; [draw] scales by [density].
 *
 * What does not move (sky, trees, snow, the machine's group) is painted once into bitmaps, so a frame on the
 * Mi A2 Lite is a few bitmaps, the coffee and the flakes. Building it takes a moment: do it off the main thread.
 */
class CoffeeScene(
    private val w: Float,
    private val h: Float,
    private val density: Float,
    private val dark: Boolean,
    private val snow: Boolean,
    spot: Spot? = null,
    private val drink: SceneDrink? = null,
    /** Without it the drink pours itself once. */
    private val live: (() -> SceneLive)? = null,
    /** Only the glass, full, its foot at the spot: the same one as under the spouts, for the lists. */
    private val bare: Boolean = false,
    /** With [bare]: the layer being changed. */
    private val lit: Int = -1,
    /** Away from the machine: the glass alone, or a steel jug that pours the layers still rising. */
    private val hand: Hand? = null,
    /** Already poured: the cup came back from somewhere, full. */
    full: Boolean = false,
    /** Only the machine's group. */
    private val rig: Boolean = false,
    /** With [bare]: the cup will turn ([spin]). */
    turns: Boolean = false,
) {
    enum class Hand { GLASS, JUG }

    private class Geo(val x: Float, val y: Float, val cupH: Float, val unit: Float, val spoutY: Float, val ground: Float)

    private val place = if (spot != null && drink != null) (spot.unit * drink.h).let { tall ->
        Geo(spot.x, spot.y, tall, spot.unit, spot.y - max(spot.unit * 1.42f, tall + spot.unit * .3f), spot.y - spot.unit * .22f)
    } else CupPlace(w, h, snow).let { Geo(it.x, it.y, it.cupH, it.cupH, it.spoutY, it.ground) }
    private val rnd = Random(77)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sprite = Paint(Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val oval = RectF()

    private var t = 0f
    private var wind = 0f
    private var gust = 0f
    private var pouring = false

    /** How far the shot is, 0 to 1. */
    var progress = 0f
        private set

    /** The main button: snow settles along its top edge. */
    var button: RectF? = null

    /** The words: the snow thins out over them. */
    var quiet: RectF? = null

    /* ---------- the cup: a low double-walled espresso glass, about as wide as it is tall ---------- */

    private val gx = place.x
    private val gy = place.y
    private val gh = place.cupH
    private val topW = gh * (drink?.ratio ?: 1.16f)
    private val look = drink?.let { cupLook(it.cup) }
    private val opaque = drink != null && !drink.cup.clear
    private val botW = topW * if (look != null) cupOutline(drink!!.cup, 1f) * 1.02f else .552f
    private val outerBend = drink?.let { lerp(9f, 3.6f, it.round) } ?: 3.6f
    private val innerBend = drink?.let { lerp(9f, 2.9f, it.round) } ?: 2.9f
    private val rx = topW * .48f
    private val ry = rx * .13f
    private val top = gy - gh
    private val inBot = gy - gh * if (look != null) look.floor + (if (opaque) .04f else 0f) else .13f

    /** Another cup than the glass: its own outline, and a wall that turns clear while it fills, so the level can be read. */
    private val own = if (look != null && !rig) CupPainter(drink!!.cup, gx, gy, gh, topW, dark, density, turns) else null
    private var solid = 1f

    /** With [bare]: turned round itself, in radians, and the coffee's surface, up or down in heights of the cup. */
    var spin: Float
        get() = own?.spin ?: 0f
        set(v) { own?.spin = v }
    var bob = 0f

    /** The cup is somewhere else for a moment. */
    var away = false

    /** The width of the handle's round end: every size of the group follows it. */
    private val d = place.unit * .8f
    private val spoutX = d * .37f
    private val tipY = place.spoutY

    private fun outer(y: Float): Float {
        val u = ((y - top) / gh).coerceIn(0f, 1f)
        if (look != null) return topW * .5f * cupOutline(drink!!.cup, u)
        return topW * .5f * (1 - (.935f * u).pow(outerBend)).pow(1 / 2.3f) * (.96f + .055f * sin(PIf * min(1f, u * 1.5f)))
    }

    private fun inner(y: Float): Float {
        if (own != null) return own.inner(y)
        val u = ((y - top) / (inBot - top)).coerceIn(0f, 1f)
        return topW * .468f * max(0f, 1 - u.pow(innerBend)).pow(1 / 1.9f) * (1 - .06f * smooth(0f, .3f, u))
    }

    private fun wall(half: (Float) -> Float, y0: Float, y1: Float, open: Boolean = false): Path {
        val n = 40
        path.rewind()
        for (i in 0..n) {
            val y = y0 + (y1 - y0) * sin(i / n.toFloat() * PIf / 2)
            if (i == 0) path.moveTo(gx - half(y), y) else path.lineTo(gx - half(y), y)
        }
        for (i in n downTo 0) {
            val y = y0 + (y1 - y0) * sin(i / n.toFloat() * PIf / 2)
            path.lineTo(gx + half(y), y)
        }
        if (!open) path.close()
        return path
    }

    private fun fillOf(p: Float) = smooth(.05f, .98f, p) * .74f
    private fun levelY(f: Float) = lerp(inBot, top + gh * .06f, f)

    /* ---------- painted once ---------- */

    private val flakeSharp = softDot(if (bare) 1 else 32, if (dark) 0xF4F7FA else 0xFFFFFF, .55f)
    private val flakeSoft = softDot(if (bare) 1 else 64, if (dark) 0xD6E0EA else 0xFFFFFF, .12f)
    private val puff = softDot(if (bare) 1 else 128, if (dark) 0xDEE4EA else 0xFFFFFF, .02f)

    private class Layer(val bitmap: Bitmap, val at: RectF)

    private fun layer(left: Float, top: Float, right: Float, bottom: Float, paint: (Canvas) -> Unit): Layer {
        val bmp = Bitmap.createBitmap(
            ceil((right - left) * density).toInt().coerceAtLeast(1), ceil((bottom - top) * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888,
        )
        val c = Canvas(bmp)
        c.scale(density, density)
        c.translate(-left, -top)
        paint(c)
        return Layer(bmp, RectF(left, top, left + bmp.width / density, top + bmp.height / density))
    }

    private val backdrop = if (bare || rig) null else layer(0f, 0f, w, h, ::paintBackdrop)
    private val groundLayer = if (bare || rig) null else layer(0f, place.ground - 12, w, h, ::paintGround)
    private val group = if (bare || hand != null) null else layer(gx - d * 1.3f, 0f, gx + d * 1.3f, tipY + d * .1f, ::paintGroup)

    private fun Canvas.put(l: Layer?) { if (l != null) drawBitmap(l.bitmap, null, l.at, sprite.apply { alpha = 255 }) }

    private fun paintBackdrop(c: Canvas) {
        if (snow) {
            c.drawRect(0f, 0f, w, h, fill.shade(
                if (dark) vertical(0f, place.ground + 20, 0f to rgb(0x0F1418), .5f to rgb(0x1B242B), 1f to rgb(0x33414C))
                else vertical(0f, place.ground + 20, 0f to rgb(0xB4C1CC), .55f to rgb(0xCDD7DF), 1f to rgb(0xE6ECF0)),
            ))
            ridge(c, place.ground - 14, h * .2f, rgb(if (dark) 0x2A3640 else 0xB9C6D0), (w / 26).roundToInt(), 3.4f, 11)
            ridge(c, place.ground + 2, h * .3f, rgb(if (dark) 0x1A242B else 0x9DADBA), (w / 52).roundToInt(), 1.8f, 29)
            // Lit windows far off.
            for ((u, dy) in listOf(.09f to -20f, .115f to -20f, .63f to -12f)) {
                val x = w * u
                val y = place.ground + dy
                val a = if (dark) .75f else .4f
                c.drawCircle(x, y, 20f, fill.shade(radial(x, y, 20f, 0f to rgb(0xF0B260, a), .18f to rgb(0xF0B260, a * .53f), 1f to rgb(0xF0B260, 0f))))
            }
        } else {
            c.drawRect(0f, 0f, w, h, fill.shade(
                if (dark) radial(w * .72f, -h * .1f, max(w, h), 0f to rgb(0x30353A), .46f to rgb(0x171A1D), 1f to rgb(0x0C0E10))
                else radial(w * .72f, -h * .1f, max(w, h), 0f to rgb(0xFFFFFF), .48f to rgb(0xECEEF0), 1f to rgb(0xD6DBDF)),
            ))
            c.drawRect(0f, 0f, w, h, fill.shade(radial(gx, gy - gh * .4f, gh * 1.7f, 0f to rgb(0xE8A054, .3f), 1f to rgb(0xE8A054, 0f))))
        }
    }

    /** A row of firs, soft with distance. */
    private fun ridge(c: Canvas, y: Float, height: Float, color: Int, n: Int, blur: Float, seed: Int) {
        val r = Random(seed)
        val trees = Path().apply { addRect(-10f, y - 2, w + 10, h + 10, Path.Direction.CW) }
        repeat(n) { i ->
            val x = (i + r.nextFloat()) / n * (w + 60) - 30
            val th = height * (.5f + r.nextFloat() * .7f)
            val tw = th * .4f
            for (s in 0 until 5) {
                val a = y + 6 - th + th * s * .17f
                val b = a + th * .32f
                val ww = tw * (.24f + s * .19f)
                trees.moveTo(x, a)
                trees.quadTo(x + ww * .25f, b - th * .05f, x + ww, b)
                trees.lineTo(x - ww, b)
                trees.quadTo(x - ww * .25f, b - th * .05f, x, a)
                trees.close()
            }
        }
        c.drawPath(trees, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) })
    }

    private fun paintGround(c: Canvas) {
        if (!snow) {
            val y = place.ground
            c.drawRect(0f, y, w, h, fill.shade(
                if (dark) vertical(y, h, 0f to rgb(0xFFFFFF, .1f), .12f to rgb(0xFFFFFF, .045f), 1f to rgb(0x000000, .35f))
                else vertical(y, h, 0f to rgb(0xFFFFFF, .95f), .12f to rgb(0xEEF1F3, .9f), 1f to rgb(0xCAD1D7, .9f)),
            ))
            c.drawRect(0f, y, w, y + 1, fill.solid(if (dark) rgb(0xFFFFFF, .22f) else rgb(0x3C4C5A, .2f)))
            return
        }
        fun dune(y: Float, phase: Float, wave: Float, freq: Float, from: Int, to: Int) {
            path.rewind()
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w + 6) {
                path.lineTo(x, y + sin(x * freq + phase) * wave + sin(x * freq * 2.6f + phase * 2) * wave * .35f)
                x += 6
            }
            path.lineTo(w + 6, h)
            path.close()
            c.drawPath(path, fill.shade(vertical(y - 8, h, 0f to rgb(from), .16f to rgb(from), 1f to rgb(to))))
        }
        dune(place.ground, 1.4f, 5f, .008f, if (dark) 0x9DB0BE else 0xFFFFFF, if (dark) 0x7D909E else 0xD3DDE5)
        dune(place.ground + (h - place.ground) * .3f, 3f, 8f, .0062f, if (dark) 0xCCD9E3 else 0xFFFFFF, if (dark) 0x98ABB9 else 0xC9D5DE)
    }

    /**
     * The Luxe's own group seen from the front: drum and lock collar, portafilter body, the round end of the handle,
     * two spouts under it. Proportions from Ninja's front photo of the ES601EU.
     */
    private fun paintGroup(c: Canvas) {
        val x = gx
        val cy = tipY - d * .52f
        val r = d / 2
        val collar = cy - d * .4f
        val band = d * .33f
        fun drum(hw: Float, y0: Float, y1: Float, bulge: Float, stops: Array<Pair<Float, Int>>) {
            path.rewind()
            path.moveTo(x - hw, y0)
            path.lineTo(x + hw, y0)
            path.lineTo(x + hw, y1)
            path.arcTo(RectF(x - hw, y1 - bulge, x + hw, y1 + bulge), 0f, 180f)
            path.close()
            c.drawPath(path, fill.shade(horizontal(x - hw, x + hw, *stops)))
        }
        fun lip(y: Float, color: Int, width: Float = 1f) =
            c.drawArc(RectF(x - d * 1.25f, y - d * .035f, x + d * 1.25f, y + d * .035f), 0f, 180f, false, line.solid(color, width))

        // The portafilter's body under the collar, and the shadow the collar throws on it.
        drum(d * .66f, collar - 4, cy + d * .2f, d * .035f, BODY)
        c.drawRect(x - d * .66f, collar, x + d * .66f, collar + d * .3f, fill.shade(vertical(collar, collar + d * .3f, 0f to rgb(0x06080A, .7f), 1f to rgb(0x06080A, 0f))))
        // The drum runs up into the machine; the lock collar is the wider band.
        val up = max(10f, collar - band)
        drum(d * 1.07f, -4f, collar - band + 2, d * .03f, DRUM)
        c.drawRect(x - d * 1.07f, 0f, x + d * 1.07f, up, fill.shade(vertical(0f, up, 0f to rgb(0x080A0C, .62f), 1f to rgb(0x080A0C, 0f))))
        drum(d * 1.25f, collar - band, collar, d * .035f, DRUM)
        lip(collar - band + d * .05f, rgb(0x14181C, .75f), max(1f, d * .014f))
        lip(collar - band + d * .068f, rgb(0xFFFFFF, .75f))
        lip(collar - 1, rgb(0xFFFFFF, .35f))
        // The red dot of the insert mark.
        path.rewind()
        path.moveTo(x - d * 1.13f, collar - d * .19f)
        path.lineTo(x - d * .9f, collar - d * .185f)
        path.lineTo(x - d * .93f, collar + d * .012f)
        path.lineTo(x - d * 1.13f, collar - d * .002f)
        path.close()
        c.drawPath(path, fill.solid(rgb(0x15181B)))
        c.drawCircle(x - d * 1.03f, collar - d * .045f, d * .022f, fill.solid(rgb(0xE0442C)))
        // The spouts: one casting that flares into an ear on each side.
        for (q in SIDES) {
            path.rewind()
            path.moveTo(x, tipY - d * .2f)
            path.lineTo(x + q * d * .5f, tipY - d * .22f)
            path.cubicTo(x + q * d * .5f, tipY - d * .16f, x + q * d * .475f, tipY - d * .13f, x + q * d * .485f, tipY - d * .09f)
            path.cubicTo(x + q * d * .5f, tipY - d * .02f, x + q * d * .42f, tipY + d * .012f, x + q * d * .35f, tipY + d * .004f)
            path.cubicTo(x + q * d * .27f, tipY - d * .005f, x + q * d * .24f, tipY - d * .075f, x + q * d * .1f, tipY - d * .085f)
            path.lineTo(x, tipY - d * .085f)
            path.close()
            c.drawPath(path, fill.shade(horizontal(
                x + q * d * .22f, x + q * d * .5f,
                0f to rgb(0x5B6167), .3f to rgb(0xCFD4D7), .5f to rgb(0xFFFFFF), .68f to rgb(0xA4ABB0), .85f to rgb(0xE6E9EB), 1f to rgb(0x596066),
            )))
            c.drawPath(path, line.solid(rgb(0x12161A, .55f), 1f))
            c.drawOval(oval.around(x + q * spoutX, tipY - d * .004f, d * .062f, d * .016f), fill.solid(rgb(0x1C0D05)))
        }
        // The round end of the handle, spun steel.
        c.drawCircle(x, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rgb(0x2A2E32); setShadowLayer(d * .1f, 0f, d * .04f, rgb(0x000000, .55f)) })
        c.drawCircle(x, cy, r * .985f, fill.shade(gradient(
            x - r, cy - r, x + r, cy + r,
            0f to rgb(0xFFFFFF), .3f to rgb(0x9AA1A7), .5f to rgb(0xE9ECEE), .72f to rgb(0x6D747A), 1f to rgb(0x2C3035),
        )))
        c.drawCircle(x, cy, r * .93f, fill.solid(rgb(0x8B9298)))
        val face = SweepGradient(x, cy, IntArray(FACE.size) { FACE[it].second }, FloatArray(FACE.size) { FACE[it].first })
        face.setLocalMatrix(Matrix().apply { setRotate(-28.6f, x, cy) })
        c.drawCircle(x, cy, r * .92f, fill.shade(face))
        var i = 0
        while (i * 1.6f < r * .9f) {
            c.drawCircle(x, cy, i * 1.6f + .4f, line.solid(if (i % 2 == 1) rgb(0xFFFFFF, .2f) else rgb(0x283038, .13f), .8f))
            i++
        }
        c.drawCircle(x, cy, r * .925f, line.solid(rgb(0x1E242A, .4f), 1f))
    }

    /* ---------- the cup and the coffee, every frame ---------- */

    private val wallTone = if (dark) 0xFFFFFF else 0x465868
    private val airShade = horizontal(
        gx - topW / 2, gx + topW / 2,
        0f to rgb(wallTone, .34f), .1f to rgb(wallTone, .12f), .5f to rgb(wallTone, .05f), .9f to rgb(wallTone, .1f), 1f to rgb(wallTone, .3f),
    )
    private val footShade = vertical(inBot - gh * .05f, gy, 0f to rgb(wallTone, 0f), 1f to rgb(wallTone, .4f))
    private val lowGlow = radial(gx + botW * .12f, inBot, botW * .55f, 0f to rgb(0xE28232, .46f), 1f to rgb(0xE28232, 0f))
    private val rimTone = if (dark) 0xFFFFFF else 0x4A5C6C
    private val rimShade = horizontal(
        gx - rx, gx + rx, 0f to rgb(rimTone, .95f), .3f to rgb(rimTone, .38f), .72f to rgb(rimTone, .52f), 1f to rgb(rimTone, .9f),
    )
    private val ropeShade = SIDES.map { q ->
        horizontal(
            gx + q * spoutX - d * .05f, gx + q * spoutX + d * .05f,
            0f to rgb(0x4A210B), .3f to rgb(0xA65F25), .52f to rgb(0xE0A45C), .75f to rgb(0x99551F), 1f to rgb(0x3D1A08),
        )
    }

    private fun drawGlass(c: Canvas) {
        if (opaque) { own!!.back(c); drawDrink(c, drink!!); return }
        val p = progress
        val f = if (drink != null) min(.74f, total()) else fillOf(p)
        val sy = levelY(f)
        val sh = inner(sy) - .5f
        val flowing = p > .08f && p < .95f
        // The outer wall, then the air between the two walls; the foot catches the coffee's colour.
        c.drawPath(wall(::outer, top, gy), fill.shade(airShade))
        c.drawArc(oval.around(gx, top, rx, ry), 180f, 180f, false, line.solid(rgb(wallTone, .28f), 1f))
        c.save()
        c.clipPath(wall(::outer, top, gy))
        c.drawRect(gx - topW, inBot - gh * .05f, gx + topW, gy + 2, fill.shade(footShade))
        c.drawOval(oval.around(gx + botW * .05f, gy - gh * .055f, botW * .3f, gh * .022f), fill.solid(rgb(0xE28C3C, .42f * f)))
        c.restore()
        if (drink != null) drawDrink(c, drink) else if (f > .012f) drawCoffee(c, p, sy, sh, flowing)
        c.drawPath(wall(::inner, top + 2, inBot, open = true), line.solid(rgb(wallTone, if (dark) .3f else .38f), 1f))
    }

    private fun drawCoffee(c: Canvas, p: Float, sy: Float, sh: Float, flowing: Boolean) {
        val ey = sh * .15f
        val crema = min((inBot - sy) * .5f, gh * (.05f + .115f * smooth(.2f, 1f, p)))
        val l = gx - topW
        val r = gx + topW
        val b = sy + gh
        c.save()
        c.clipPath(wall(::inner, sy, inBot))
        c.drawRect(l, sy, r, b, fill.shade(vertical(sy, inBot, 0f to rgb(0x6A3513), .42f to rgb(0x32160A), 1f to rgb(0x140804))))
        // While it pours, crema tumbles down the cup and climbs back up.
        if (flowing) for (i in 0 until 28) {
            val k = (t * (.24f + (i % 5) * .045f) + i * .137f) % 1f
            val x = gx + (if (i % 2 == 1) spoutX else -spoutX) * .9f + sin(i * 2.4f + t * .4f) * sh * .42f
            val y = sy + crema + k * (inBot - sy - crema) * .92f
            c.drawOval(
                oval.around(x, y, gh * .05f + (i % 4) * gh * .014f, gh * .03f + (i % 3) * gh * .016f),
                fill.solid(rgb(if (i % 3 != 0) 0xB9702F else 0xDBA05C, sin(k * PIf) * .3f * (1 - k))),
            )
        }
        path.rewind()
        path.moveTo(l, sy)
        for (j in 0..18) path.lineTo(l + topW * 2 * j / 18, sy + crema * 1.45f + noise(t * .5f, j * 1.7f) * gh * .012f)
        path.lineTo(r, sy)
        path.close()
        c.drawPath(path, fill.shade(vertical(
            sy, sy + crema * 1.5f + .1f,
            0f to rgb(0xD8994F), .5f to rgb(0xBD7634), .72f to rgb(0x924E1E, .75f), 1f to rgb(0x5A2A0E, 0f),
        )))
        c.drawRect(l, sy, r, b, fill.shade(horizontal(
            gx - sh, gx + sh,
            0f to rgb(0x080301, .6f), .18f to rgb(0x080301, .06f), .32f to rgb(0xFFCD8C, .13f), .72f to rgb(0x080301, .05f), 1f to rgb(0x080301, .58f),
        )))
        c.drawRect(l, sy, r, b, fill.shade(lowGlow))
        c.restore()
        // The surface.
        c.drawOval(oval.around(gx, sy, sh, ey), fill.shade(radial(
            gx - sh * .12f, sy, sh * 1.1f, 0f to rgb(0xEDBD7C), .6f to rgb(0xCF8F49), 1f to rgb(0xA5632A),
        )))
        val hair = max(1f, gh * .01f)
        for (m in 0 until 7) {
            val r1 = .24f + m * .105f
            val from = (m * .9f + t * .12f) * DEG
            c.drawArc(
                oval.around(gx + sin(m.toFloat()) * sh * .08f * (1 - r1), sy, sh * r1, ey * r1), from, (1.1f + (m % 3) * .55f) * DEG, false,
                line.solid(if (m % 2 == 1) rgb(0x7A3E14, .4f) else rgb(0xFCDEAA, .4f), hair),
            )
        }
        if (flowing) {
            c.save()
            path.rewind()
            path.addOval(oval.around(gx, sy, sh, ey), Path.Direction.CW)
            c.clipPath(path)
            SIDES.forEachIndexed { i, q ->
                for (n in 0 until 2) {
                    val k = (t * 1.5f + n / 2f + i * .23f) % 1f
                    c.drawOval(oval.around(gx + q * spoutX * .9f, sy, sh * k * .4f, ey * k * .4f), line.solid(rgb(0xFFE9C4, .65f * (1 - k)), hair))
                }
            }
            c.restore()
        }
    }

    /* ---------- a drink of layers: what is in it now, the layers rising one after the other ---------- */

    private val filled = FloatArray(drink?.layers?.size ?: 0).also { f -> live?.invoke()?.fills?.forEachIndexed { i, v -> if (i in f.indices) f[i] = v } }
    private var flow = 0f
    private var head = 0f
    /** How far the jug is tipped, and the colour running out of it. */
    private var tip = 0f
    private var milk = 0xF4EAD9
    private var alone = 0f

    private fun total(): Float {
        var a = 0f
        for (i in filled.indices) a += filled[i] * drink!!.layers[i].f
        return a
    }

    /** How much the full drink is; the glass shows how high each one stands, but an opaque cup is full to just under its rim, or it would hide its drink. */
    private val brim = drink?.layers?.sumOf { it.f.toDouble() }?.toFloat() ?: 1f
    private fun surfaceY() = gh * bob + if (opaque) lerp(inBot, top + topW * .5f * look!!.deep * .55f, min(1f, total() / brim)) else lerp(inBot, top + gh * .07f, min(1f, total() * 1.04f))

    /** Half the depth of the drink's surface, in half widths. */
    private val flat = if (opaque) look!!.deep * .92f else .15f

    init { if (full && drink != null) { alone = 99f; filled.fill(1f) } }

    /** All of it is in the cup and nothing runs. */
    val poured: Boolean get() = filled.all { it > .99f } && flow < .02f

    /** Something moves faster than steam: coffee is running or the drink is rising. */
    val busy: Boolean get() = pouring || flow > 0 || moving || tip > 0 || clearing
    private var clearing = false

    private var moving = false

    private fun stepDrink(dt: Float, dk: SceneDrink) {
        alone += dt
        if (opaque) {
            val part = total() / brim
            val see = if (bare) lit >= 0 else part > .01f && part < .985f
            val was = solid
            solid = if (alone > 90) (if (see) 0f else 1f) else (solid + if (see) -dt * 5 else dt * 1.6f).coerceIn(0f, 1f)
            clearing = solid != was
        }
        val now = live?.invoke()
        fun want(i: Int) = if (now == null) 1f else now.fills.getOrElse(i) { 1f }
        val runs = now?.flow ?: (dk.brown && alone < 2.6f)
        flow = (flow + if (runs) dt * 6 else -dt * 3.5f).coerceIn(0f, 1f)
        head = if (runs) min(1f, head + dt * 3.2f) else if (flow > 0) head else 0f
        var gap = 0f
        for (i in filled.indices) gap += abs(want(i) - filled[i]) * dk.layers[i].f
        moving = gap > .002f
        if (hand == Hand.JUG) {
            val i = filled.indices.firstOrNull { filled[it] < want(it) - .004f }
            tip = (tip + if (i != null) dt * 2.6f else -dt * 1.8f).coerceIn(0f, 1f)
            if (i != null) milk = dk.layers[i].color
            // Nothing runs before the jug is tipped.
            if (tip < .7f) return
        }
        var q = max(.14f, (if (now != null) 1.4f else 1.1f) * gap) * dt
        // The coffee has to reach the glass first.
        if (now == null && dk.brown && head < 1 && alone < 1) q = 0f
        for (i in filled.indices.reversed()) if (filled[i] > want(i)) filled[i] = max(want(i), filled[i] - q * 3 / dk.layers[i].f)
        for (i in filled.indices) if (q > 0 && filled[i] < want(i)) {
            val add = min(q / dk.layers[i].f, want(i) - filled[i])
            filled[i] += add
            q -= add * dk.layers[i].f
        }
    }

    private fun drawDrink(c: Canvas, dk: SceneDrink) {
        val all = total()
        if (all < .012f) return
        val sy = surfaceY()
        val sh = inner(sy) - .5f
        val ey = sh * flat
        val seen = dk.layers.indices.filter { filled[it] * dk.layers[it].f > .002f }
        if (seen.isEmpty()) return
        c.save()
        c.clipPath(wall(::inner, sy, inBot))
        // The layers run into each other where they meet: milk clouds into coffee, foam sits on top with a sharper edge.
        val stops = ArrayList<Pair<Float, Int>>()
        var acc = 0f
        seen.forEachIndexed { n, i ->
            val color = dk.layers[i].color
            val a = acc / all
            acc += filled[i] * dk.layers[i].f
            val b = min(1f, acc / all)
            val deep = light(color) < .3f
            val soft = min((b - a) * .45f, if (light(color) > .85f) .03f else .1f)
            stops += (if (n > 0) a + soft else 0f) to if (deep) tint(color, 0x100602, .45f) else tint(color, 0x785434, .1f)
            stops += (a + b) / 2 to if (deep) tint(color, 0x783A14, .16f) else rgb(color)
            stops += (if (n < seen.lastIndex) b - soft else 1f) to if (deep) tint(color, 0x965222, .3f) else rgb(color)
        }
        c.drawRect(gx - topW, sy, gx + topW, sy + gh, fill.shade(gradient(0f, inBot, 0f, sy, *stops.toTypedArray())))
        if (lit in filled.indices) {
            var below = 0f
            for (i in 0 until lit) below += filled[i] * dk.layers[i].f
            val y1 = lerp(inBot, sy, below / all)
            val y0 = lerp(inBot, sy, (below + filled[lit] * dk.layers[lit].f) / all)
            c.drawRect(gx - topW, y0, gx + topW, y1, fill.solid(rgb(0xFFBE64, .3f)))
            for (y in listOf(y0, y1 - 1.5f)) c.drawRect(gx - topW, y, gx + topW, y + 1.5f, fill.solid(rgb(0xFFB14A)))
        }
        // Coffee tumbling in while it pours.
        if (flow > .1f) for (i in 0 until 24) {
            val k = (t * (.24f + (i % 5) * .045f) + i * .137f) % 1f
            val x = gx + (if (i % 2 == 1) spoutX else -spoutX) * .8f + sin(i * 2.4f + t * .4f) * sh * .36f
            c.drawOval(
                oval.around(x, sy + k * (inBot - sy) * .92f, gh * .05f + (i % 4) * gh * .012f, gh * .03f + (i % 3) * gh * .014f),
                fill.solid(rgb(if (i % 3 != 0) 0xB9702F else 0xDBA05C, sin(k * PIf) * .3f * (1 - k) * flow)),
            )
        }
        if (seen.any { dk.layers[it].ice }) for (i in 0 until 6) {
            val s = topW * .25f
            val a = min(1f, all * 1.6f)
            val y = sy + s * (.32f + (i shr 1) * 1.02f + (i % 2) * .4f)
            if (y + s * .6f > inBot) continue
            c.save()
            c.translate(gx + (if (i % 2 == 1) 1 else -1) * topW * (.13f + (i % 3) * .035f), y)
            c.rotate(((i * 1.7f) % 1.1f - .5f + sin(t * .5f + i) * .03f) * DEG)
            oval.around(0f, 0f, s / 2, s / 2)
            c.drawRoundRect(oval, s * .2f, s * .2f, fill.shade(gradient(-s / 2, -s / 2, s / 2, s / 2, 0f to rgb(0xFFFFFF, .62f * a), .45f to rgb(0xFFFFFF, .12f * a), 1f to rgb(0xFFFFFF, .3f * a))))
            c.drawRoundRect(oval, s * .2f, s * .2f, line.solid(rgb(0xFFFFFF, .55f * a), 1f))
            oval.set(-s * .32f, -s * .34f, s * .18f, -s * .14f)
            c.drawRoundRect(oval, s * .08f, s * .08f, fill.solid(rgb(0xFFFFFF, .3f * a)))
            c.restore()
        }
        val tone = dk.layers[seen.last()].color
        val pale = light(tone) > .6f
        val k = if (pale) .55f else 1f
        c.drawRect(gx - topW, sy, gx + topW, sy + gh, fill.shade(horizontal(
            gx - sh, gx + sh,
            0f to rgb(0x080301, .5f * k), .18f to rgb(0x080301, .05f), .32f to rgb(0xFFE1B4, .15f), .72f to rgb(0x080301, .05f), 1f to rgb(0x080301, .5f * k),
        )))
        c.drawRect(gx - topW, sy, gx + topW, sy + gh, fill.shade(drinkGlow))
        c.restore()
        // The surface.
        val milk = pale && seen.any { light(dk.layers[it].color) < .3f }
        c.save()
        path.rewind()
        path.addOval(oval.around(gx, sy, sh, ey), Path.Direction.CW)
        c.clipPath(path)
        c.drawRect(gx - sh, sy - ey, gx + sh, sy + ey, fill.shade(radial(
            gx - sh * .1f, sy - ey * .2f, sh, 0f to tint(tone, 0xFFFFFF, .28f), .62f to rgb(tone), 1f to if (milk) rgb(0xC98D52) else tint(tone, 0x3C1C08, .3f),
        )))
        val hair = max(1f, gh * .008f)
        for (m in 0 until 6) {
            val r1 = .3f + m * .11f
            c.drawArc(
                oval.around(gx, sy, sh * r1, ey * r1), (m * .9f + t * .12f) * DEG, (1 + (m % 3) * .5f) * DEG, false,
                line.solid(if (milk) rgb(0xB0703A, .28f) else if (m % 2 == 1) rgb(0x3C1806, .25f) else rgb(0xFFEBC8, .3f), hair),
            )
        }
        if (flow > .1f) SIDES.forEachIndexed { i, q ->
            for (n in 0 until 2) {
                val r1 = (t * 1.5f + n / 2f + i * .23f) % 1f
                c.drawOval(oval.around(gx + q * min(spoutX, sh * .7f), sy, r1 * sh * .3f, r1 * ey * .42f), line.solid(rgb(0xFFE9C4, .65f * (1 - r1) * flow), hair))
            }
        }
        c.restore()
        // What floats is all one sees of the ice in a cup.
        if (opaque && seen.any { dk.layers[it].ice }) FLOES.forEachIndexed { i, (a, b, turn) ->
            val s = topW * .2f
            c.save()
            c.translate(gx + sh * a, sy + ey * b + sin(t * .8f + i * 2) * .5f)
            c.rotate(turn * .5f * DEG)
            oval.set(-s / 2, -s * .34f, s / 2, s * .18f)
            c.drawRoundRect(oval, s * .12f, s * .12f, fill.shade(gradient(-s / 2, -s * .34f, s / 2, s * .2f, 0f to rgb(0xFAFDFF, .92f), .5f to rgb(0xD6E2EA, .5f), 1f to rgb(0xECF4F9, .72f))))
            c.drawRoundRect(oval, s * .12f, s * .12f, line.solid(rgb(0xFFFFFF, .7f), max(.6f, gh * .006f)))
            c.restore()
        }
    }

    private val drinkGlow = radial(gx + botW * .12f, inBot, botW * .6f, 0f to rgb(0xE28C3C, .34f), 1f to rgb(0xE28C3C, 0f))

    /** Toppings lie on the full drink's surface, in its perspective. */
    private fun drawTops(c: Canvas, tops: List<Topping>) {
        if (tops.isEmpty() || filled.any { it < .985f }) return
        val y = surfaceY()
        val r = inner(y)
        val ey = r * flat
        val cream = Topping.CREAM in tops
        val up = if (cream) r * .62f else 0f
        val q = r / 26
        fun rnd(i: Int, k: Float = .618034f, o: Float = .13f) = (o + i * k) % 1f
        if (cream) for ((a, u, high) in CREAM) {
            val x0 = gx - r * a
            val x1 = gx + r * a
            val yy = y - r * u
            path.rewind()
            path.moveTo(x0, yy)
            path.cubicTo(gx - r * a * 1.08f, yy - r * high, gx + r * a * 1.08f, yy - r * high * 1.15f, x1, yy)
            path.cubicTo(gx + r * a * .7f, yy + ey * a * 1.1f, gx - r * a * .7f, yy + ey * a * 1.1f, x0, yy)
            c.drawPath(path, fill.shade(horizontal(x0, x1, 0f to rgb(0xD9CDB9), .3f to rgb(0xFFFDF8), 1f to rgb(0xD3C5AE))))
        }
        fun chips(n: Int, o: Float, cw: (Int) -> Float, ch: Float, turn: (Int) -> Float, color: (Int) -> Int) = repeat(n) { i ->
            val a = 2 * PIf * rnd(i, .618f, o)
            val e = sqrt(rnd(i, .414f, o + .2f)) * .82f
            c.save()
            c.translate(gx + cos(a) * e * r * (if (cream) .7f else 1f), y + sin(a) * e * ey - up * (1 - e * e) * .9f)
            c.rotate(turn(i))
            c.drawOval(oval.around(0f, 0f, cw(i) * q, ch * q), fill.solid(rgb(color(i))))
            c.restore()
        }
        for (k in tops) when (k) {
            Topping.CREAM -> Unit
            Topping.DRIZZLE -> {
                path.rewind()
                for (i in 0 until 34) {
                    val u = i / 33f * 2 - 1
                    val px = gx + u * r * .8f
                    val py = y - up * (1 - u * u) * .95f + sin(i * 1.25f) * ey * .55f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                line.strokeCap = Paint.Cap.ROUND
                c.drawPath(path, line.solid(rgb(0xA9641F), 1.4f * q))
                line.strokeCap = Paint.Cap.BUTT
            }
            Topping.COCOA, Topping.CINNAMON -> chips(60, .1f, { .45f + .35f * rnd(it, .3f) }, .4f, { 0f }) { if (k == Topping.COCOA) 0x3F2216 else 0x9A5A2E }
            Topping.SHAVINGS -> chips(13, .3f, { 1.9f }, .55f, { -40 + 80 * rnd(it, .7f) }) { 0x3A2014 }
            Topping.NUTS -> chips(14, .4f, { 1.4f }, .9f, { (rnd(it, .43f) - .5f) * DEG }) { if (it % 3 != 0) 0x9DBB64 else 0x6E8F3E }
        }
    }

    private fun pourDrink(c: Canvas) {
        if (flow <= 0) return
        val sy = surfaceY() + 1
        val reach = min(spoutX, inner(sy) - d * .06f)
        val end = lerp(tipY - 1, sy, head.pow(1.6f))
        SIDES.forEachIndexed { i, q -> rope(c, i, end, flow, -q * (spoutX - reach + d * .02f)) }
    }

    /** The milk jug over the glass, its lip a little above the rim, tipped to the left; it pours while a layer rises. */
    private fun drawJug(c: Canvas) {
        val e = tip * tip * (3 - 2 * tip)
        val lx = gx + d * .1f
        val ly = top - d * lerp(.66f, .4f, e)
        val jw = d * 1.02f
        val jh = d * 1.2f
        if (tip > .55f) {
            val y1 = surfaceY() + 1
            val a = (tip - .55f) / .45f
            val w0 = d * .085f * a
            val w1 = d * .05f * a
            val end = lx - d * .06f + sin(t * 9) * .5f
            path.rewind()
            path.moveTo(lx - w0 * .3f, ly)
            path.quadTo(lx - w0 * 1.1f, ly + d * .16f, end - w1 / 2, y1)
            path.lineTo(end + w1 / 2, y1)
            path.quadTo(lx + w0 * .3f, ly + d * .16f, lx + w0 * .9f, ly)
            path.close()
            c.drawPath(path, fill.shade(horizontal(lx - w0, lx + w0, 0f to tint(milk, 0x5A3C24, .35f), .45f to tint(milk, 0xFFFFFF, .35f), 1f to tint(milk, 0x5A3C24, .28f))))
            val r = t * 1.4f % 1
            c.drawOval(oval.around(lx - d * .06f, y1, inner(y1) * .5f * r, inner(y1) * flat * .47f * r), line.solid(rgb(0xFFFFFF, .5f * a * (1 - r)), 1f))
        }
        c.save()
        c.translate(lx, ly)
        c.rotate(-lerp(.62f, 1.2f, e) * DEG)
        // The handle is on the far side of the lip, then the body, its rim and the dark inside.
        line.strokeCap = Paint.Cap.ROUND
        path.rewind(); path.moveTo(jw, jh * .16f); path.cubicTo(jw * 1.42f, jh * .12f, jw * 1.42f, jh * .8f, jw * 1.06f, jh * .76f)
        c.drawPath(path, line.solid(rgb(0x15181A), d * .12f))
        path.rewind(); path.moveTo(jw * 1.04f, jh * .12f); path.cubicTo(jw * 1.4f, jh * .1f, jw * 1.42f, jh * .5f, jw * 1.33f, jh * .64f)
        c.drawPath(path, line.solid(rgb(0xFFFFFF, .22f), d * .02f))
        path.rewind()
        path.moveTo(0f, 0f); path.quadTo(jw * .1f, jh * .07f, jw * .1f, jh * .2f); path.cubicTo(jw * .08f, jh * .5f, -jw * .02f, jh * .62f, 0f, jh * .92f)
        path.quadTo(jw * .54f, jh * 1.06f, jw * 1.08f, jh * .92f); path.cubicTo(jw * 1.1f, jh * .62f, jw, jh * .5f, jw, 0f); path.quadTo(jw * .55f, jh * .1f, 0f, 0f)
        c.drawPath(path, fill.shade(horizontal(0f, jw * 1.08f, *STEEL)))
        c.drawPath(path, fill.shade(vertical(jh * .5f, jh, 0f to rgb(0, 0f), 1f to rgb(0, .45f))))
        path.rewind()
        path.moveTo(0f, 0f); path.quadTo(jw * .2f, -jh * .085f, jw * .56f, -jh * .08f); path.quadTo(jw * .96f, -jh * .07f, jw, 0f)
        path.quadTo(jw * .96f, jh * .07f, jw * .56f, jh * .075f); path.quadTo(jw * .2f, jh * .07f, 0f, 0f)
        c.drawPath(path, fill.solid(rgb(0x14181A)))
        c.drawPath(path, line.solid(rgb(0xEEF1F3), d * .022f))
        line.strokeCap = Paint.Cap.BUTT
        c.restore()
    }

    private class Streak(val path: Path, val shade: Shader)

    private val streaks = listOf(
        streak(-.95f, .075f, .8f, .06f, .86f), streak(-.76f, .11f, .32f, .12f, .7f), streak(-.6f, .03f, .22f, .14f, .62f),
        streak(.88f, .05f, .62f, .08f, .84f), streak(.7f, .035f, .24f, .16f, .6f),
    )

    private fun streak(x0: Float, width: Float, a: Float, u0: Float, u1: Float): Streak {
        val y0 = top + gh * u0
        val y1 = top + gh * u1
        val alpha = min(1f, a * if (dark) 1f else 1.15f)
        val p = Path()
        for (i in 0..16) lerp(y0, y1, i / 16f).let { y -> (gx + outer(y) * x0).let { x -> if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) } }
        for (i in 16 downTo 0) lerp(y0, y1, i / 16f).let { y -> p.lineTo(gx + outer(y) * (x0 + width), y) }
        p.close()
        return Streak(p, vertical(y0, y1, 0f to rgb(0xFFFFFF, 0f), .2f to rgb(0xFFFFFF, alpha), .7f to rgb(0xFFFFFF, a * .55f), 1f to rgb(0xFFFFFF, 0f)))
    }

    private fun drawGlassFront(c: Canvas) {
        if (opaque) { own!!.front(c, solid); return }
        own?.flutes(c)
        streaks.forEach { c.drawPath(it.path, fill.shade(it.shade)) }
        val edge = if (dark) rgb(0xFFFFFF, .42f) else rgb(0x3C4E5E, .46f)
        c.drawPath(wall(::outer, top, gy, open = true), line.solid(edge, 1.1f))
        c.drawLine(gx - outer(gy), gy, gx + outer(gy), gy, line.solid(edge, 1.1f))
        line.strokeWidth = max(1.5f, gh * .015f)
        c.drawOval(oval.around(gx, top, rx, ry), line.shade(rimShade))
    }

    /** One of the two streams, from its spout down to [end]. */
    private fun rope(c: Canvas, side: Int, end: Float, amount: Float, lean: Float = -SIDES[side] * d * .035f) {
        val y0 = tipY - 1
        if (end <= y0 || amount <= 0) return
        val q = SIDES[side]
        val x = gx + q * spoutX
        val seed = side * 4.1f
        val n = 22
        fun mid(k: Float) = x + noise(t * 2.2f - k * 3, seed) * k * 1.6f * (gh / 150) + lean * sqrt(k)
        fun half(k: Float) = lerp(d * .1f, d * .05f, k.pow(.45f)) * amount * (1 + .13f * sin(k * 21 - t * 17 + seed) * k) / 2
        path.rewind()
        for (i in 0..n) (i / n.toFloat()).let { k -> if (i == 0) path.moveTo(mid(k) - half(k), y0) else path.lineTo(mid(k) - half(k), lerp(y0, end, k)) }
        for (i in n downTo 0) (i / n.toFloat()).let { k -> path.lineTo(mid(k) + half(k), lerp(y0, end, k)) }
        path.close()
        c.drawPath(path, fill.shade(ropeShade[side]))
        c.save()
        c.clipPath(path)
        for (i in 0 until 9) {
            val k = (t * 1.9f + i / 9f + seed) % 1f
            c.drawOval(
                oval.around(x + lean * k + sin(i * 3f) * d * .015f, y0 + k * k * (end - y0), d * .011f, 5 + k * 12),
                fill.solid(if (i % 2 == 1) rgb(0xFFE2B0, .55f) else rgb(0x3C1806, .45f)),
            )
        }
        c.restore()
    }

    private fun drop(c: Canvas, x: Float, y: Float, r: Float) {
        if (r <= 0) return
        path.rewind()
        path.moveTo(x, y - r * 1.9f)
        path.cubicTo(x + r * .35f, y - r, x + r, y - r * .5f, x + r, y + r * .1f)
        path.arcTo(RectF(x - r, y - r * .9f, x + r, y + r * 1.1f), 0f, 180f)
        path.cubicTo(x - r, y - r * .5f, x - r * .35f, y - r, x, y - r * 1.9f)
        c.drawPath(path, fill.shade(radial(x - r * .3f, y - r * .2f, r * 1.4f, 0f to rgb(0xD89A55), .5f to rgb(0x8A4A1A), 1f to rgb(0x371607))))
    }

    private fun drawPour(c: Canvas) {
        val p = progress
        val amount = smooth(.03f, .1f, p) * (1 - smooth(.92f, .985f, p))
        val y0 = tipY - 1
        val level = levelY(fillOf(p)) + 1
        // Near the bottom the bowl is narrower than the spouts: the coffee lands on the wall and runs down it.
        var meets = top
        while (meets < inBot && inner(meets) > spoutX * .95f) meets += 1
        val land = min(level, meets)
        val run = if (level > meets + 1) smooth(.08f, .11f, p) * amount else 0f
        if (run > 0) for (q in SIDES) for ((color, width) in WALL_RUN) {
            path.rewind()
            for (i in 0..14) {
                val y = lerp(meets - d * .03f, level + 1, i / 14f)
                val x = gx + q * min(spoutX * .95f, inner(y) - d * .025f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            line.strokeCap = Paint.Cap.ROUND
            c.drawPath(path, line.solid(rgb(color, run), d * width))
            line.strokeCap = Paint.Cap.BUTT
        }
        val end = if (p < .09f) lerp(y0, land, smooth(.03f, .09f, p).pow(1.6f)) else land
        rope(c, 0, end, amount)
        rope(c, 1, end, amount)
        // Before and after the shot, a drop forms on the left spout and falls.
        if (p < .03f || p >= .95f) {
            val k = (t % 4.2f) / 4.2f
            val x = gx - spoutX
            val r = d * .034f * smooth(0f, .6f, k)
            val z = (k - .8f) / .2f
            if (z < 0) drop(c, x, y0 + r * 1.6f, r)
            else if (z < .75f) drop(c, x, y0 + z * z * 1.8f * (land - y0), d * .03f)
            else if (p > .5f) c.drawOval(oval.around(x, land, (z - .75f) * d * .8f, (z - .75f) * d * .13f), line.solid(rgb(0xFFE2B4, (1 - z) * 2.6f), 1f))
        }
    }

    /** What the cup does to the ground: warm light through the coffee, and the hollow it has melted (or its shadow). */
    private fun drawUnderCup(c: Canvas) {
        // No light comes through a cup.
        val f = if (opaque) 0f else (if (drink != null) min(.74f, total()) else fillOf(progress)) / .74f
        fun pool(x: Float, y: Float, hw: Float, hh: Float, vararg stops: Pair<Float, Int>) {
            c.save()
            c.translate(x, y)
            c.scale(hw, hh)
            c.drawRect(-1f, -1f, 1f, 1f, fill.shade(radial(0f, 0f, 1f, *stops)))
            c.restore()
        }
        if (snow) {
            val a = if (dark) .3f + .42f * f else .14f + .24f * f
            val mid = if (dark) .14f + .16f * f else .06f + .08f * f
            pool(gx, gy, gh * 1.55f, gh * .34f, 0f to rgb(0xFFAA50, a), .4f to rgb(0xFAA048, mid), 1f to rgb(0xFAA048, 0f))
            val hollow = if (dark) 0x222A32 else 0x607282
            pool(gx, gy - 1, botW * .78f, botW * .16f, 0f to rgb(hollow, .62f), .45f to rgb(hollow, .62f), 1f to rgb(hollow, 0f))
        } else {
            pool(gx, gy, botW * .95f, botW * .15f, 0f to rgb(0x000000, if (dark) .75f else .34f), 1f to rgb(0x000000, 0f))
            if (f > .02f) pool(gx + botW * .34f, gy + 8, botW * .9f, botW * .14f, 0f to rgb(0xEC9642, .5f * f), 1f to rgb(0xEC9642, 0f))
        }
    }

    private val lip = Path().apply {
        moveTo(gx - botW * .95f, gy + gh * .12f)
        for (i in 0..20) {
            val u = i / 20f * 2 - 1
            lineTo(gx + u * botW * .95f, gy + 2 - cos(u * 2.2f) * gh * .02f + sin(u * 9) * 1.4f + abs(u) * gh * .055f)
        }
        lineTo(gx + botW * .95f, gy + gh * .12f)
        close()
    }
    private val lipShade = vertical(
        gy - 3, gy + gh * .13f, 0f to rgb(if (dark) 0xE6DCCF else 0xFFFFFF), 1f to if (dark) rgb(0xAAB8C4, 0f) else rgb(0xE4EBF0, 0f),
    )

    /* ---------- steam ---------- */

    private class Puff(var k: Float, var x: Float, val speed: Float, val phase: Float)

    private val puffs = List(15) { Puff(it / 15f, (rnd.nextFloat() - .5f) * .8f, .7f + rnd.nextFloat() * .6f, rnd.nextFloat() * 6) }
    private val steamPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { if (dark) xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }

    private fun drawSteam(c: Canvas) {
        val hot = if (drink != null) (if (drink.hot && (hand != Hand.GLASS || filled.size < 2 || filled.count { it > .1f } > 1)) smooth(.1f, .5f, total()) else 0f) else smooth(.12f, .7f, progress)
        if (hot <= 0) return
        val y0 = if (drink != null) surfaceY() else levelY(fillOf(progress))
        for (q in puffs) {
            val k = q.k
            val size = gh * (.2f + k * .62f)
            val x = gx + q.x * rx + sin(k * 5 + q.phase + t * .5f) * gh * .1f * k + wind * k * k * gh * .5f
            steamPaint.alpha = (sin(k.pow(.6f) * PIf) * (if (dark) .17f else .5f) * hot * 255).toInt().coerceIn(0, 255)
            c.drawBitmap(puff, null, oval.around(x, y0 - k * gh * 1.5f, size * .36f, size * .75f), steamPaint)
        }
    }

    /* ---------- snow ---------- */

    private class Flake(val z: Float) {
        var x = 0f; var y = 0f; var phase = 0f; var fall = 0f

        /** How much of it the warm air over the cup has melted. */
        var melt = 0f
    }

    private class Bit(var x: Float, var y: Float, val vx: Float, var vy: Float, val size: Float) { var life = 1f }

    private val flakes = if (!snow) emptyList() else List(min(420, (w * h / 1150).roundToInt())) { Flake(rnd.nextFloat().pow(1.7f)).also { f -> renew(f, anywhere = true) } }
    private val bits = ArrayList<Bit>()
    private var heap: FloatArray? = null

    private fun renew(f: Flake, anywhere: Boolean = false) {
        f.x = rnd.nextFloat() * (w + 160) - 80
        f.y = if (anywhere) rnd.nextFloat() * h else -14f
        f.phase = rnd.nextFloat() * 9
        f.fall = lerp(17f, 62f, f.z) * (.8f + rnd.nextFloat() * .4f)
        f.melt = 0f
    }

    private fun stepSnow(dt: Float) {
        val b = button
        val pile = b?.let {
            val n = ceil(it.width() / SEG).toInt() + 1
            heap?.takeIf { a -> a.size == n } ?: FloatArray(n) { i -> 1.5f + 1.6f * max(0f, noise(i * .11f, 3f)) }.also { a -> heap = a }
        }
        for (f in flakes) {
            val before = f.y
            f.y += f.fall * dt
            f.x += (wind * lerp(26f, 120f, f.z) + sin(t * .9f + f.phase) * lerp(4f, 12f, f.z)) * dt
            // Warm air above the cup pushes the flakes aside and melts them.
            val dx = f.x - gx
            if (abs(dx) < gh * .5f && f.y > top - gh * 1.1f && f.y < top + 6) {
                f.melt += dt * 1.6f
                f.x += (if (dx > 0) 16 else -16) * dt
                if (f.melt > 1) { renew(f); continue }
            } else f.melt = 0f
            if (b != null && pile != null && f.z > .3f && f.x > b.left + 14 && f.x < b.right - 14) {
                val i = ((f.x - b.left) / SEG).roundToInt()
                val surface = b.top - pile[i.coerceIn(pile.indices)]
                if (before <= surface && f.y >= surface) {
                    for (k in -4..4) if (i + k in pile.indices) pile[i + k] = min(9f, pile[i + k] + .34f * exp(-k * k / 7f))
                    renew(f)
                    continue
                }
            }
            val land = min(place.ground + f.z * (h - place.ground) * .9f, h + 10)
            if (f.y > land || f.x < -90 || f.x > w + 90) renew(f)
        }
        bits.forEach { it.vy += 420 * dt; it.x += it.vx * dt; it.y += it.vy * dt; it.life -= dt * .9f }
        bits.removeAll { it.life <= 0 || it.y > h + 10 }
    }

    /** Snow thins out where there are words to read. */
    private fun hush(f: Flake): Float {
        val q = quiet ?: return 1f
        val away = max(max(q.left - f.x, f.x - q.right), max(q.top - f.y, f.y - q.bottom))
        return lerp(.1f, 1f, smooth(-6f, 26f, away))
    }

    private fun drawFlakes(c: Canvas, near: Boolean) {
        for (f in flakes) {
            if ((f.z >= .34f) != near) continue
            val big = f.z > .86f
            val s = if (big) lerp(9f, 17f, (f.z - .86f) / .14f) else lerp(1.7f, 5.2f, f.z)
            sprite.alpha = ((if (big) .42f else lerp(.45f, .95f, f.z)) * (1 - f.melt) * hush(f) * 255).toInt().coerceIn(0, 255)
            c.drawBitmap(if (big) flakeSoft else flakeSharp, null, oval.around(f.x, f.y, s / 2, s / 2), sprite)
        }
    }

    private fun drawHeap(c: Canvas) {
        val b = button ?: return
        val pile = heap ?: return
        val r = b.height() / 2
        path.rewind()
        var first = true
        // Along the pill's top edge, fading out where it curves down.
        fun edge(i: Int, lift: (Float) -> Float) {
            val x = min(i * SEG, b.width())
            val fromEnd = min(x, b.width() - x)
            val k = smooth(r * .3f, r * 1.05f, fromEnd)
            if (k <= 0) return
            val y = b.top + if (fromEnd < r) r - sqrt(max(0f, r * r - (r - fromEnd) * (r - fromEnd))) else 0f
            if (first) path.moveTo(b.left + x, y + lift(k)) else path.lineTo(b.left + x, y + lift(k))
            first = false
        }
        for (i in pile.indices) edge(i) { k -> -pile[i] * k }
        for (i in pile.indices.reversed()) edge(i) { k -> (1.6f + 1.7f * max(0f, noise(i * .13f, 8f)) + pile[i] * .22f) * k }
        path.close()
        c.save()
        c.translate(0f, 1.5f)
        c.drawPath(path, fill.solid(rgb(0x0A141E, .3f)))
        c.restore()
        c.drawPath(path, fill.shade(vertical(b.top - 9, b.top + 6, 0f to rgb(0xFFFFFF), .6f to rgb(if (dark) 0xE6EDF3 else 0xF4F8FB), 1f to rgb(0xB9C7D3))))
    }

    /* ---------- what the screen calls ---------- */

    /** Starts the shot again, with a gust when someone asked for it. */
    fun pour(gust: Boolean = false) {
        progress = 0f
        pouring = true
        if (gust) this.gust = min(3f, this.gust + 1.6f)
    }

    /** Reduced motion: the finished cup, nothing moving. */
    fun still() {
        progress = 1f
        pouring = false
        if (drink != null) {
            alone = 99f
            val want = live?.invoke()?.fills ?: drink.layers.map { 1f }
            for (i in filled.indices) filled[i] = want.getOrElse(i) { 1f }
        }
        step(.001f)
    }

    /** The snow slides off the button. */
    fun shake() {
        val b = button ?: return
        val pile = heap ?: return
        for (i in 4 until pile.size - 4) {
            if (pile[i] > 1.2f) bits += Bit(b.left + i * SEG, b.top - 2, (rnd.nextFloat() - .5f) * 60, -40 - rnd.nextFloat() * 70, 2 + rnd.nextFloat() * 4)
            pile[i] = .4f
        }
    }

    fun step(dt: Float) {
        t += dt
        gust *= .25f.pow(dt)
        wind = .25f * noise(t * .25f, 2f) + gust
        if (pouring) {
            progress = min(1f, progress + dt / POUR_S)
            if (progress >= 1f) pouring = false
        }
        for (q in puffs) {
            q.k += dt * .13f * q.speed
            if (q.k > 1) { q.k = 0f; q.x = (rnd.nextFloat() - .5f) * .8f }
        }
        if (drink != null) stepDrink(dt, drink)
        if (snow) stepSnow(dt)
    }

    /** Everything behind the words and the button. */
    fun draw(c: Canvas) {
        c.save()
        c.scale(density, density)
        if (rig) { c.put(group); c.restore(); return }
        c.put(backdrop)
        if (snow) drawFlakes(c, near = false)
        c.put(groundLayer)
        // Another drink: its glass slides in under the spouts.
        val come = if (drink != null && !bare) min(1f, alone / .42f) else 1f
        if (come < 1) {
            val inn = 1 - (1 - come).pow(4)
            c.saveLayerAlpha(null, (inn * 255).toInt())
            c.translate((1 - inn) * gh * .9f, 0f)
        }
        if (away) { c.put(group); drawSteam(c); if (come < 1) c.restore(); c.restore(); return }
        drawUnderCup(c)
        drawGlass(c)
        if (drink != null) drawTops(c, drink.tops)
        if (come < 1) { drawGlassFront(c); c.restore() }
        if (bare) { drawGlassFront(c); c.restore(); return }
        if (hand == Hand.JUG) drawJug(c) else if (hand == null) { if (drink != null) pourDrink(c) else drawPour(c) }
        c.put(group)
        if (come >= 1) drawGlassFront(c)
        if (snow) c.drawPath(lip, fill.shade(lipShade))
        drawSteam(c)
        if (snow) drawFlakes(c, near = true)
        c.restore()
    }

    /** The snow lying on the button, and what falls off it. */
    fun drawFront(c: Canvas) {
        if (!snow) return
        c.save()
        c.scale(density, density)
        drawHeap(c)
        for (b in bits) {
            sprite.alpha = (min(1f, b.life * 1.6f) * 255).toInt().coerceIn(0, 255)
            c.drawBitmap(flakeSharp, null, oval.around(b.x, b.y, b.size / 2, b.size / 2), sprite)
        }
        c.restore()
    }

    internal companion object {
        /** How long the shot takes to pour, seconds. */
        const val POUR_S = 9f

        /** Width of one column of the snow on the button, dp. */
        const val SEG = 3f
        const val PIf = PI.toFloat()
        const val DEG = (180 / PI).toFloat()
        /** The dome of cream, from its foot up: half width, height it starts at, its own height, in half widths of the drink. */
        val CREAM = listOf(Triple(.96f, 0f, .34f), Triple(.72f, .24f, .32f), Triple(.44f, .46f, .28f), Triple(.17f, .64f, .24f))
        val FLOES = listOf(Triple(-.42f, .1f, .5f), Triple(.3f, -.35f, -.3f), Triple(.12f, .45f, .2f))
        val SIDES = floatArrayOf(-1f, 1f)
        val WALL_RUN = listOf(0x6B3413 to .062f, 0xC98743 to .026f)

        val DRUM = arrayOf(
            0f to rgb(0x2D3136), .05f to rgb(0x8E959B), .13f to rgb(0xE9ECEE), .22f to rgb(0xF7F8F9), .27f to rgb(0x7F868C), .33f to rgb(0x4D5359),
            .4f to rgb(0xAAB0B5), .5f to rgb(0xDFE3E5), .62f to rgb(0xB4BABF), .7f to rgb(0x666D73), .78f to rgb(0xD3D7DA), .88f to rgb(0xF3F5F6),
            .95f to rgb(0x8B9298), 1f to rgb(0x2B2F33),
        )
        val BODY = arrayOf(
            0f to rgb(0x24282C), .07f to rgb(0x747B81), .14f to rgb(0xE4E7E9), .22f to rgb(0xAEB4B9), .3f to rgb(0x4C5257), .7f to rgb(0x3D4348),
            .8f to rgb(0xC4C9CD), .88f to rgb(0xEFF1F2), .94f to rgb(0x80878D), 1f to rgb(0x1F2326),
        )
        val STEEL = arrayOf(
            0f to rgb(0x6B747A), .1f to rgb(0xE9ECEE), .24f to rgb(0xB2BABF), .4f to rgb(0x6A7278), .56f to rgb(0xC3C9CD), .72f to rgb(0xF3F5F6),
            .86f to rgb(0x8D959B), 1f to rgb(0x434A4F),
        )
        val FACE = arrayOf(
            0f to rgb(0xB9BFC4), .08f to rgb(0xF4F6F7), .17f to rgb(0xA7AEB4), .3f to rgb(0xC9CED2), .38f to rgb(0x9AA1A7), .5f to rgb(0xB9BFC4),
            .58f to rgb(0xF4F6F7), .67f to rgb(0xA7AEB4), .8f to rgb(0xD0D5D8), .88f to rgb(0x9AA1A7), 1f to rgb(0xB9BFC4),
        )

        fun rgb(rgb: Int, a: Float = 1f): Int = ((a.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or rgb
        fun tint(color: Int, to: Int, k: Float): Int {
            fun part(shift: Int) = lerp((color shr shift and 255).toFloat(), (to shr shift and 255).toFloat(), k).roundToInt() shl shift
            return -0x1000000 or part(16) or part(8) or part(0)
        }

        /** How bright a colour is, 0 to 1. */
        fun light(color: Int) = ((color shr 16 and 255) * .3f + (color shr 8 and 255) * .59f + (color and 255) * .11f) / 255

        fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
        fun smooth(a: Float, b: Float, v: Float): Float = ((v - a) / (b - a)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        fun noise(t: Float, k: Float) = sin(t * 1.3f + k) * .5f + sin(t * 2.7f + k * 2.1f) * .3f + sin(t * 5.1f + k * .7f) * .2f

        fun gradient(x0: Float, y0: Float, x1: Float, y1: Float, vararg s: Pair<Float, Int>): Shader =
            LinearGradient(x0, y0, x1, y1, IntArray(s.size) { s[it].second }, FloatArray(s.size) { s[it].first }, Shader.TileMode.CLAMP)
        fun vertical(y0: Float, y1: Float, vararg s: Pair<Float, Int>) = gradient(0f, y0, 0f, y1, *s)
        fun horizontal(x0: Float, x1: Float, vararg s: Pair<Float, Int>) = gradient(x0, 0f, x1, 0f, *s)
        fun radial(x: Float, y: Float, r: Float, vararg s: Pair<Float, Int>): Shader =
            RadialGradient(x, y, max(r, .1f), IntArray(s.size) { s[it].second }, FloatArray(s.size) { s[it].first }, Shader.TileMode.CLAMP)

        /** A round white dot fading out from [core] of its radius. */
        fun softDot(size: Int, color: Int, core: Float): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            val r = size / 2f
            Canvas(it).drawCircle(r, r, r, Paint(Paint.ANTI_ALIAS_FLAG).shade(radial(r, r, r, 0f to rgb(color), core to rgb(color, .85f), 1f to rgb(color, 0f))))
        }

        fun Paint.shade(s: Shader) = apply { color = -0x1000000; shader = s }
        fun Paint.solid(c: Int) = apply { shader = null; color = c }
        fun Paint.solid(c: Int, width: Float) = solid(c).apply { strokeWidth = width }
        fun RectF.around(x: Float, y: Float, hw: Float, hh: Float) = apply { set(x - hw, y - hh, x + hw, y + hh) }
    }
}
