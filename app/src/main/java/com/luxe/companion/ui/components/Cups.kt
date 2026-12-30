package com.luxe.companion.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.luxe.companion.data.Cup
import com.luxe.companion.ui.components.CoffeeScene.Companion.around
import com.luxe.companion.ui.components.CoffeeScene.Companion.horizontal
import com.luxe.companion.ui.components.CoffeeScene.Companion.lerp
import com.luxe.companion.ui.components.CoffeeScene.Companion.radial
import com.luxe.companion.ui.components.CoffeeScene.Companion.rgb
import com.luxe.companion.ui.components.CoffeeScene.Companion.shade
import com.luxe.companion.ui.components.CoffeeScene.Companion.solid
import com.luxe.companion.ui.components.CoffeeScene.Companion.vertical
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val PIf = PI.toFloat()

/**
 * What a cup measures. [size]: height (times the glass's) and width in heights, for each [Vessel]; [wall] and [floor]: how thick, in half
 * widths and heights; [deep]: half the depth of the rim in half widths; [side]: what stands out at each side, in widths of the cup.
 */
internal class CupLook(private val size: FloatArray, val wall: Float, val floor: Float, val deep: Float, val side: Float) {
    fun high(v: Vessel) = size[v.ordinal * 2]
    fun wide(v: Vessel) = size[v.ordinal * 2 + 1]
}

private val LOOKS: Map<Cup, CupLook> = mapOf(
    Cup.CAFE to CupLook(floatArrayOf(1.04f, .94f, 1.02f, .8f, 1f, .64f, 1f, .7f), .07f, .09f, .13f, 0f),
    Cup.PORCELAIN to CupLook(floatArrayOf(.86f, 1.36f, .84f, 1.2f, .8f, 1.12f, .8f, 1.12f), .06f, .15f, .19f, .22f),
    Cup.STONEWARE to CupLook(floatArrayOf(.92f, 1.12f, .92f, 1f, .86f, .92f, .88f, .92f), .09f, .08f, .19f, .24f),
    Cup.PAPER to CupLook(floatArrayOf(1.08f, .9f, 1.1f, .76f, 1.04f, .66f, 1.04f, .68f), .035f, .04f, .17f, 0f),
    Cup.STEEL to CupLook(floatArrayOf(1f, 1f, 1f, .84f, .98f, .68f, .98f, .72f), .07f, .07f, .18f, 0f),
) + POTS.mapValues { (_, p) -> CupLook(p.size, p.wall, .08f, p.deep, if (p.handle != null) .24f else 0f) }

/** Null for the double-walled glass, which [CoffeeScene] draws itself. */
internal fun cupLook(k: Cup): CupLook? = LOOKS[k]

/** Half the width at [u], 0 at the rim to 1 at the foot, in halves of the rim. [belly]: how square the glass is, 3.6 (a bowl) to 9. */
internal fun cupOutline(k: Cup, u: Float, belly: Float = 3.6f): Float {
    fun corner(r: Float) = if (u <= 1 - r) 0f else 1 - sqrt(1 - ((u - 1 + r) / r * .86f).pow(2))
    return when (k) {
        Cup.GLASS -> (1 - (.935f * u).pow(belly)).pow(1 / 2.3f) * (.96f + .055f * sin(PIf * min(1f, u * 1.5f)))
        Cup.CAFE -> 1 - .2f * u - .05f * corner(.06f)
        Cup.PORCELAIN -> max((1 - (.955f * u).pow(3.1f)).pow(1 / 1.75f), if (u > .93f) .5f else 0f)
        Cup.STONEWARE -> 1 + .035f * sin(PIf * u) - .22f * corner(.17f)
        Cup.PAPER -> 1 - .27f * u
        Cup.STEEL -> 1 - .1f * u - .12f * corner(.14f)
        else -> POTS.getValue(k).out(u)
    }
}

private fun stops(vararg s: Pair<Float, Int>) = Array(s.size) { s[it].first to rgb(s[it].second) }
private val CLAY = stops(0f to 0x6E4A33, .1f to 0x97694A, .28f to 0xC99A74, .5f to 0xAB7B57, .8f to 0x835B3F, 1f to 0x5E3F2B)
private val KRAFT = stops(0f to 0x64452B, .08f to 0x8A6340, .27f to 0xC0905F, .45f to 0xA97B4F, .78f to 0x80593A, 1f to 0x553A24)
private val BODY = mapOf(
    Cup.PORCELAIN to stops(0f to 0xA9A49C, .07f to 0xD9D4CB, .26f to 0xFFFDF9, .42f to 0xF7F3EC, .72f to 0xDCD6CC, .92f to 0xB0AAA0, 1f to 0xC4BEB4),
    Cup.STONEWARE to stops(0f to 0x2C3B3B, .08f to 0x4A6161, .27f to 0x8EA39D, .42f to 0x6F8782, .74f to 0x465D5C, .93f to 0x293837, 1f to 0x3A4C4B),
    Cup.PAPER to stops(0f to 0xB5AFA4, .08f to 0xDDD8CD, .27f to 0xFDFBF6, .45f to 0xF2EEE5, .76f to 0xD3CDC0, .94f to 0xAAA498, 1f to 0xBDB7AB),
    Cup.STEEL to stops(0f to 0x4D555B, .08f to 0x8D969C, .24f to 0xEEF1F2, .36f to 0xCFD5D8, .6f to 0x9AA2A8, .8f to 0x7A8389, .93f to 0xA9B1B6, 1f to 0x596168),
)
/** Light and dark side of the rim, then dark and light of the inside. */
private val RIMS = mapOf(
    Cup.PORCELAIN to intArrayOf(0xFFFFFF, 0xCFC9BE, 0xB9B2A6, 0xF4F0E8), Cup.STONEWARE to intArrayOf(0xA5785A, 0x6D4B36, 0x31403F, 0x7C918C),
    Cup.PAPER to intArrayOf(0xFFFEFA, 0xC9C3B6, 0xA8A195, 0xECE7DC), Cup.STEEL to intArrayOf(0xFAFBFC, 0x8B949A, 0x4A5258, 0xB9C0C5),
)
private val BARE = intArrayOf(0xC8BEB0, 0xA0968A, 0x6D6158, 0xA89A8C)

/**
 * The cups besides the double-walled glass: same painter, same light. [CoffeeScene] asks for the outline and hands over the two moments of
 * painting, behind the drink and in front of it. ([x], [y]) its foot, [h] and [w] its size, in dp; [density] dots to a dp. A cup that
 * stands is painted once into pictures; one that [turns] each time anew. The web's twin is web/src/cups.ts: change both.
 */
internal class CupPainter(private val kind: Cup, private val x: Float, private val y: Float, private val h: Float, private val w: Float, private val dark: Boolean, private val density: Float, private val turns: Boolean = false) {
    private val look = LOOKS.getValue(kind)
    private val pot = POTS[kind]
    private val top = y - h
    private val half = w / 2
    val ry = half * look.deep
    private val thick = look.wall
    private val bend = ry * .62f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val oval = RectF()
    private val clay = if (pot == null) null else PotPainter(kind, Stand(x, top, half, h - bend, h, ry, bend, thick), density, kept = turns)

    /** Turned round itself, in radians. */
    var spin = 0f

    private fun at(u: Float) = half * cupOutline(kind, u)

    /** Half the room inside at height [yy]. */
    fun inner(yy: Float) = max(1f, at(((yy - top) / (h - bend)).coerceIn(0f, 1f)) - half * thick * 1.4f)

    /** The part of the body from [a] to [b] (0 rim, 1 foot), its edges bent like the rim is. */
    private fun band(a: Float, b: Float) = Path().apply {
        val n = if (pot != null) 60 else 26
        val ya = top + h * a
        val yb = if (b == 1f) y - bend else top + h * b
        arcTo(RectF().around(x, ya, at(a), lerp(ry, bend, a)), 180f, -180f)
        for (i in 1..n) { val k = sin(i / n.toFloat() * PIf / 2); lineTo(x + at(lerp(a, b, k)), lerp(ya, yb, k)) }
        arcTo(RectF().around(x, yb, at(b), lerp(ry, bend, b)), 0f, 180f)
        for (i in n downTo 1) { val k = sin(i / n.toFloat() * PIf / 2); lineTo(x - at(lerp(a, b, k)), lerp(ya, yb, k)) }
        close()
    }
    private val body = band(0f, 1f)

    private fun across(s: Array<Pair<Float, Int>>, hw: Float = half) = horizontal(x - hw, x + hw, *s)

    /** While the cup turns, its handle goes round with it: before the wall when it is at the back, after it when it is in front. */
    private fun handle(c: Canvas, front: Boolean) {
        val side = cos(spin); val near = sin(spin)
        if (front != near > .001f) return
        if (pot != null) {
            val p = pot.handle ?: return
            val x0 = at(p.a) - half * .06f; val x1 = at(p.b) - half * .08f; val out = w * look.side * 1.22f
            val y0 = top + h * p.a + near * ry * .9f; val y1 = top + h * p.b + near * ry * .75f
            val bow = floatArrayOf(x + x0 * side, y0, x + (x0 + out * 1.3f) * side, y0 - h * .05f, x + (half + out * 1.14f) * side, y1 - h * .04f, x + x1 * side, y1)
            clay!!.handle(bow, h * p.thick / 2)?.let { c.drawPaint(fill.shade(it), bow, h * p.thick) }
            return
        }
        if (kind != Cup.PORCELAIN && kind != Cup.STONEWARE) return
        val stone = kind == Cup.STONEWARE
        val a = if (stone) .17f else .1f; val b = if (stone) .74f else .6f
        val x0 = x + at(a) - half * .06f; val x1 = x + at(b) - half * .08f; val out = w * look.side * if (stone) 1.24f else 1.1f
        val y0 = top + h * a; val y1 = top + h * b; val t = h * if (stone) .115f else .09f
        fun path(dx: Float, dy: Float) = Path().apply { moveTo(x0, y0 + dy); cubicTo(x0 + out * 1.3f + dx, y0 - h * .04f + dy, x + half + out * 1.12f + dx, y1 - h * .06f + dy, x1, y1 + dy) }
        c.save()
        c.translate(x, near * ry * .8f); c.scale(if (abs(side) < .04f) .04f else side, 1f); c.translate(-x, 0f)
        c.drawPath(path(0f, 0f), line.solid(rgb(if (stone) 0x22302F else 0x968F83), t * 1.12f))
        line.shade(if (stone) horizontal(x + half, x + half + out, *stops(0f to 0x3B504F, .6f to 0x6C837F, 1f to 0x4A6160)) else horizontal(x + half, x + half + out, *stops(0f to 0xCBC5BA, .6f to 0xFBF8F2, 1f to 0xD8D2C7))).strokeWidth = t * .86f
        c.drawPath(path(0f, 0f), line)
        c.drawPath(path(-t * .06f, -t * .2f), line.solid(if (stone) rgb(0xD6E8E2, .4f) else rgb(0xFFFFFF, .95f), max(.6f, t * .16f)))
        c.restore()
    }
    private fun Canvas.drawPaint(p: Paint, bow: FloatArray, t: Float) =
        drawRect(minOf(bow[0], bow[2], min(bow[4], bow[6])) - t * 1.2f, min(bow[1], bow[7]) - t * 1.7f, maxOf(bow[0], bow[2], max(bow[4], bow[6])) + t * 1.2f, max(bow[1], bow[7]) + t * 1.7f, p)

    private fun saucer(c: Canvas) {
        if (kind != Cup.PORCELAIN) return
        val sx = w * (.5f + look.side); val sy = sx * .15f; val yy = y - sy * .42f
        c.drawOval(oval.around(x, yy + sy * .22f, sx * .97f, sy), fill.shade(across(stops(0f to 0x8D877C, .3f to 0xCFC9BE, .7f to 0xA59F94, 1f to 0x7D776D), sx)))
        c.drawOval(oval.around(x, yy, sx, sy), fill.shade(across(stops(0f to 0xC9C3B8, .27f to 0xFFFDF9, .6f to 0xECE7DE, 1f to 0xBDB7AC), sx)))
        c.drawOval(oval, line.solid(rgb(0xFFFFFF, .9f), max(.6f, h * .008f)))
        c.save(); c.translate(x + sx * .04f, yy + sy * .05f); c.scale(sx * .7f, sy * .72f)
        c.drawRect(-1f, -1f, 1f, 1f, fill.shade(radial(0f, 0f, 1f, 0f to rgb(0x463A2C, .55f), .3f to rgb(0x463A2C, .55f), 1f to rgb(0x463A2C, 0f)))); c.restore()
    }

    private fun paintBack(c: Canvas) {
        saucer(c)
        handle(c, front = false)
        val tone = RIMS[kind] ?: BARE
        // the hollow, seen through the wall while it fills
        c.drawPath(body, fill.shade(across(arrayOf(0f to rgb(tone[2], .55f), .3f to rgb(tone[3], .55f), .7f to rgb(tone[3], .55f), 1f to rgb(tone[2], .55f)))))
        c.drawOval(oval.around(x, top, half, ry), fill.shade(clay?.inside(spin) ?: vertical(top - ry, top + ry, 0f to rgb(tone[2]), 1f to rgb(tone[3]))))
    }

    private fun paintWall(c: Canvas) {
        c.drawPath(body, fill.shade(clay?.let { it.wall(spin) ?: across(stops(0f to 0x8F857A, .28f to 0xE6DDD0, 1f to 0x8A8074)) } ?: across(BODY.getValue(kind))))
        when (kind) {
            Cup.STONEWARE -> {
                var s = 41L
                fun r(): Float { s = s * 16807 % 2147483647; return s / 2147483647f }
                c.save(); c.clipPath(body)
                repeat(70) {
                    val u = .06f + r() * .66f; val b = (r() * 2 - 1) * 1.35f - spin; val a = atan2(sin(b), cos(b)); val q = h * (.004f + r() * r() * .013f); val pale = r() < .3f
                    if (abs(a) <= 1.45f) c.drawOval(oval.around(x + at(u) * sin(a), top + h * u + ry * cos(a) * .8f, q * max(.35f, cos(a)), q), fill.solid(if (pale) rgb(0xC48C60, .55f) else rgb(0x1C1E1C, .62f)))
                }
                c.restore()
                c.drawPath(band(.79f, 1f), fill.shade(across(CLAY)))
                hoop(c, .79f, rgb(0x18201F, .55f), h * .012f)
            }
            Cup.PAPER -> {
                val sleeve = band(.3f, .78f)
                c.drawPath(sleeve, fill.shade(across(KRAFT)))
                c.save(); c.clipPath(sleeve); line.solid(rgb(0x342010, .34f), max(.5f, w * .008f))
                val step = 1.5f / 16; val off = -((spin % step) + step) % step
                for (i in -15..16) { val q = sin(i * step + off); c.drawLine(x + at(.3f) * q, top + h * .3f, x + at(.8f) * q, top + h * .84f, line) }
                c.restore()
                hoop(c, .3f, rgb(0x28180C, .4f), h * .008f); hoop(c, .78f, rgb(0x28180C, .4f), h * .008f)
            }
            Cup.STEEL -> {
                c.drawPath(body, fill.shade(vertical(top, y, 0f to rgb(0xFFFFFF, .12f), .55f to rgb(0xFFFFFF, 0f), 1f to rgb(0x0C1014, .34f))))
                hoop(c, .87f, rgb(0x1E242A, .35f), h * .008f)
            }
            else -> Unit
        }
        // the counter darkens the foot
        if (kind != Cup.STEEL) c.drawPath(body, fill.shade(vertical(top + h * .6f, y, 0f to rgb(0x1E160E, 0f), 1f to rgb(0x1E160E, .26f))))
    }
    private fun hoop(c: Canvas, u: Float, color: Int, wide: Float) = c.drawArc(oval.around(x, top + h * u, at(u), lerp(ry, bend, u)), 0f, 180f, false, line.solid(color, max(.5f, wide)))

    private fun paintRim(c: Canvas) {
        // a ring as thick as the wall
        val ring = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addOval(RectF().around(x, top, half * 1.012f, ry * 1.03f), Path.Direction.CW); addOval(RectF().around(x, top, half * (1 - thick), ry * (1 - thick * 1.7f)), Path.Direction.CW)
        }
        val tone = RIMS[kind] ?: BARE
        c.drawPath(ring, fill.shade(clay?.rim() ?: across(stops(0f to tone[1], .28f to tone[0], .62f to tone[0], 1f to tone[1]))))
        c.drawOval(oval.around(x, top, half * (1 - thick), ry * (1 - thick * 1.7f)), line.solid(rgb(0x1E1A16, .28f), max(.5f, h * .006f)))
        handle(c, front = true)
    }

    /* A cup that stands: three pictures, painted once. */
    private class Part(val bitmap: Bitmap, val at: RectF)
    private fun part(paint: (Canvas) -> Unit): Part {
        val r = density
        val hw = w * (.5f + look.side) + 3; val l = x - hw; val t = top - ry - 3; val high = h + ry * 2 + 6
        val b = Bitmap.createBitmap(ceil(hw * 2 * r).toInt(), ceil(high * r).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(b).apply { scale(r, r); translate(-l, -t); paint(this) }
        return Part(b, RectF(l, t, l + b.width / r, t + b.height / r))
    }
    private val still = if (turns || kind == Cup.CAFE) null else Triple(part(::paintBack), part(::paintWall), part(::paintRim))
    private val stamp = Paint(Paint.FILTER_BITMAP_FLAG)
    private fun Canvas.put(p: Part, a: Float = 1f) = drawBitmap(p.bitmap, null, p.at, stamp.apply { alpha = (a * 255).toInt() })

    /** Behind the drink: saucer, handle, the inside of the cup. */
    fun back(c: Canvas) { if (still != null) c.put(still.first) else paintBack(c) }

    /** In front of the drink: the wall, [solid] 0 (clear) to 1, and the rim. */
    fun front(c: Canvas, solid: Float) {
        if (still != null) c.put(still.second, lerp(.16f, 1f, solid)) else paintWall(c)
        if (solid < 1) c.drawPath(body, line.solid(rgb(if (dark) 0xFFFFFF else 0x32404C, .5f * (1 - solid)), 1.2f))
        if (still != null) c.put(still.third) else paintRim(c)
    }

    /** The flutes of the café glass: narrower towards the sides. */
    private val light = vertical(top + h * .24f, y, 0f to rgb(0xFFFFFF, 0f), .12f to rgb(0xFFFFFF, if (dark) .34f else .6f), 1f to rgb(0xFFFFFF, if (dark) .2f else .42f))
    private val shadow: Shader = vertical(top + h * .24f, y, 0f to rgb(0x140C06, 0f), .12f to rgb(0x140C06, if (dark) .3f else .2f), 1f to rgb(0x140C06, .12f))
    fun flutes(c: Canvas) {
        val n = 9; val step = PIf / 2 / (n + .6f)
        line.shade(light).strokeWidth = max(.7f, w * .011f)
        for (i in -n..n) {
            val s = sin(i * step - ((spin % step) + step) % step); val x0 = x + at(.24f) * s; val x1 = x + at(.97f) * s
            line.shader = light; c.drawLine(x0, top + h * .24f, x1, y - h * .03f, line)
            line.shader = shadow; c.drawLine(x0 + w * .014f, top + h * .25f, x1 + w * .012f, y - h * .03f, line)
        }
    }
}
