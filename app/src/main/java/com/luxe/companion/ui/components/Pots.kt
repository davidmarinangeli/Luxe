package com.luxe.companion.ui.components

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import com.luxe.companion.data.Cup
import java.util.stream.IntStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Twelve cups of pottery. What a cup's wall looks like is a picture of it laid flat (web/src/cupskins, one copy for both apps); here it is
 * bent around the cup and lit like the rest of the scene. The web does this on the graphics chip (web/src/potshader.ts); this is the same
 * arithmetic dot by dot on the processor's cores, so what the tests draw is what a phone draws. A cup that stands is painted once and kept.
 */

private const val PIf = PI.toFloat()
private const val TAU = 2 * PIf

/** How much of a skin's height is the wall; the rest is the inside. */
private const val SPLIT = .74f
private const val INNER = 1.2f

private fun ss(a: Float, b: Float, v: Float): Float { val t = min(1f, max(0f, (v - a) / (b - a))); return t * t * (3 - 2 * t) }
private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Narrower towards the foot, from [r] over it. */
private fun corner(u: Float, r: Float) = if (u <= 1 - r) 0f else 1 - sqrt(1 - ((u - 1 + r) / r * .86f).pow(2))
private fun bubbles(u: Float) = (if (u < .14f) 1 - .085f * ss(.02f, .14f, u) else .915f + .085f * abs(sin(PIf * (u - .14f) / .2867f)).pow(.62f)) - .34f * corner(u, .1f)

/** The handle: where it leaves and meets the wall, and how thick, in heights. */
internal class PotHandle(val a: Float, val b: Float, val thick: Float)

/** [size]: height (times the glass's) and width in heights, for a cup, a mug, a tall glass and a tumbler; [ring]: the colour of the rim. */
internal class PotShape(val size: FloatArray, val wall: Float, val deep: Float, val ring: Int, val handle: PotHandle? = null, val out: (Float) -> Float)

private val LOW = floatArrayOf(.92f, 1.12f, .92f, 1f, .88f, .92f, .9f, .9f)
private val BEAKER = floatArrayOf(1f, 1.02f, 1f, .88f, .98f, .72f, .98f, .76f)
private val HIGH = floatArrayOf(1.1f, .86f, 1.12f, .76f, 1.04f, .66f, 1.04f, .68f)
private fun FloatArray.cup(h: Float, w: Float) = copyOf().also { it[0] = h; it[1] = w }

/** The order is the one of the small sheet. */
internal val POTS: Map<Cup, PotShape> = linkedMapOf(
    Cup.TERRACOTTA to PotShape(BEAKER, .075f, .19f, 0xC18C56) { u -> 1 - .25f * u - .1f * corner(u, .06f) },
    Cup.RIBBED to PotShape(floatArrayOf(.88f, 1.3f, .86f, 1.14f, .82f, 1.04f, .84f, 1.04f), .06f, .19f, 0x7A4C32, PotHandle(.12f, .7f, .085f)) { u -> if (u > .945f) .56f else 1 - .06f * ss(0f, .1f, u) - .05f * u - .36f * u * u * u },
    Cup.SPECKLED to PotShape(LOW, .07f, .19f, 0x9A7858, PotHandle(.14f, .68f, .1f)) { u -> 1 + .02f * sin(PIf * u) - .7f * corner(u, .46f) },
    Cup.FLUTED to PotShape(BEAKER.cup(.98f, 1.1f), .065f, .18f, 0xA98360) { u -> 1 - .17f * u - .12f * corner(u, .07f) },
    Cup.TWOTONE to PotShape(BEAKER.cup(1.04f, .92f), .08f, .18f, 0x8D8882) { u -> 1 + .015f * sin(PIf * u) - .3f * corner(u, .13f) },
    Cup.DIPPED to PotShape(BEAKER, .065f, .18f, 0x7C6548) { u -> 1 - .05f * u + .012f * sin(u * 27 + 1) * ss(.05f, .15f, u) * (1 - ss(.62f, .72f, u)) - .62f * corner(u, .34f) },
    Cup.DUSK to PotShape(LOW, .075f, .2f, 0xC07C56, PotHandle(.16f, .66f, .115f)) { u -> 1 + .01f * sin(PIf * u) - .5f * corner(u, .4f) },
    Cup.BUBBLE to PotShape(HIGH, .07f, .19f, 0xD9987C, out = ::bubbles),
    Cup.LAGOON to PotShape(HIGH, .07f, .19f, 0xDCC4A4, out = ::bubbles),
    Cup.DRIP to PotShape(LOW.cup(.96f, 1.08f), .07f, .2f, 0xC96F3E) { u -> 1 + .01f * sin(PIf * u) - .46f * corner(u, .36f) },
    Cup.MINT to PotShape(LOW.cup(.94f, 1.08f), .085f, .2f, 0xE2EFD6) { u -> 1 + .014f * sin(u * 7) - .58f * corner(u, .44f) },
    Cup.CELADON to PotShape(LOW.cup(.94f, 1.08f), .085f, .2f, 0x9DCBAA) { u -> 1 - .012f * sin(u * 7) - .56f * corner(u, .42f) },
)

/** A wall laid flat: its colour, and how it leans (red, green) and shines (blue), each at full size and halved again and again. */
internal class Skin(val w: Int, val h: Int, colour: IntArray, lean: IntArray) {
    val colour = halves(colour)
    val lean = halves(lean)

    private fun halves(full: IntArray): List<IntArray> {
        val all = mutableListOf(full)
        var cw = w; var ch = h
        while (all.size < 5 && cw > 32) {
            val a = all.last(); val nw = cw / 2; val nh = max(1, ch / 2)
            all += IntArray(nw * nh) { i ->
                val x = i % nw * 2; val y = min(ch - 1, i / nw * 2); val y1 = min(ch - 1, y + 1)
                val p = a[y * cw + x]; val q = a[y * cw + x + 1]; val r = a[y1 * cw + x]; val s = a[y1 * cw + x + 1]
                fun part(k: Int) = ((p shr k and 255) + (q shr k and 255) + (r shr k and 255) + (s shr k and 255) + 2) / 4 shl k
                -0x1000000 or part(16) or part(8) or part(0)
            }
            cw = nw; ch = nh
        }
        return all
    }
}

/** The pictures, from the app's assets: one sheet with every cup small, for the shelves and for a cup that turns, and one of each for a cup that stands before you. */
internal object Skins {
    /** Set when the app starts; without them the cups are plain clay. */
    @Volatile var assets: AssetManager? = null

    private const val SMALL = 640
    private const val LARGE = 2048
    private val small = HashMap<Cup, Skin>()
    private val large = object : LinkedHashMap<String, Skin>(4, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Skin>) = size > 2
    }

    private fun height(p: PotShape, w: Int) = (w / 2f / PIf * (2 / p.size[1]) / SPLIT).roundToInt()

    /** The skin for a cup [half] a rim wide in dots. Reads the file the first time: never on the main thread. [quick]: only what is at hand already, if it can. */
    fun of(cup: Cup, half: Float, quick: Boolean = false): Skin? {
        val a = assets ?: return null
        val sample = if (half * 5 <= SMALL) 0 else if (half * TAU <= LARGE / 2 * 1.15f) 2 else 1
        if (sample > 0) {
            synchronized(large) { large["$cup$sample"] }?.let { return it }
            if (!quick) runCatching { read(a, cup, sample) }.getOrNull()?.let { s -> synchronized(large) { large["$cup$sample"] = s }; return s }
        }
        synchronized(small) {
            if (small.isEmpty()) runCatching {
                val sheet = a.open("small.webp").use { BitmapFactory.decodeStream(it) } ?: return null
                var y = 0
                for ((k, p) in POTS) { val h = height(p, SMALL); small[k] = Skin(SMALL, h, sheet.rows(y, h), sheet.rows(y + h, h)); y += 2 * h }
                sheet.recycle()
            }
            return small[cup]
        }
    }

    private fun read(a: AssetManager, cup: Cup, sample: Int): Skin? {
        val pic = a.open("${cup.key}.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val h = pic.height / 2
        return Skin(pic.width, h, pic.rows(0, h), pic.rows(pic.height - h, h)).also { pic.recycle() }
    }

    private fun Bitmap.rows(y: Int, n: Int) = IntArray(width * n).also { getPixels(it, 0, width, 0, y, width, n) }
}

/** A cup as it stands: its rim's middle ([x], [top]), [half] the rim's width, [body] from rim to foot along the middle, [ry] and [bend] half the depths of rim and foot. */
internal class Stand(val x: Float, val top: Float, val half: Float, val body: Float, val h: Float, val ry: Float, val bend: Float, val wall: Float)

/**
 * Paints the parts of one cup, [r] dots to a dp. [kept]: the cup will turn, so what does not change with it is worked out once.
 * Each part is a shader to fill the part's outline with.
 */
internal class PotPainter(private val cup: Cup, private val f: Stand, private val r: Float, private val kept: Boolean = false) {
    private val shape = POTS.getValue(cup)
    private val one = 1 / f.half
    private val out = FloatArray(129) { shape.out(min(1f, it / 127f)) }
    private val many = if (kept || f.half * r > 170) 1 else 2
    private val px = one / r
    private val skin get() = Skins.of(cup, f.half * r, quick = kept)
    private val tall = f.body * one
    private val deep = f.ry * one
    private val bend = f.bend * one
    private val eyeY = min(.5f, deep)
    private val eyeZ = sqrt(1 - eyeY * eyeY)

    private fun width(u: Float): Float { val x = min(1f, max(0f, u)) * 127; val i = x.toInt(); return out[i] + (out[i + 1] - out[i]) * (x - i) }

    /** One part's dots: the box ([bx], [by]) in dp with [w] × [h] dots. */
    private inner class Sheet(val bx: Float, val by: Float, wide: Float, high: Float, private val many: Int = this@PotPainter.many) {
        val w = max(1, ceil(wide * r).toInt())
        val h = max(1, ceil(high * r).toInt())
        val dots = IntArray(w * h)
        private val pic by lazy { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        val at = Matrix().apply { setScale(1 / r, 1 / r); postTranslate(bx, by) }
        fun shader(): Shader {
            pic.setPixels(dots, 0, w, 0, 0, w, h)
            return BitmapShader(pic, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(at) }
        }
        /** Every row on whichever core is free; [dot] adds one sample at (x, y) from the middle of the rim, in halves of the rim. */
        fun fill(dot: (n: Int, x: Float, y: Float, l: Lamp) -> Unit): Shader {
            IntStream.range(0, h).parallel().forEach { j ->
                val l = Lamp()
                for (i in 0 until w) {
                    l.clear()
                    for (b in 0 until many) for (a in 0 until many) {
                        dot(((j * many + b) * w + i) * many + a, ((i + (a + .5f) / many) / r + bx - f.x) * one, ((j + (b + .5f) / many) / r + by - f.top) * one, l)
                    }
                    dots[j * w + i] = l.dot(many * many)
                }
            }
            return shader()
        }
    }

    /** What light falls on a dot, and the colour it gives back. One for each row: nothing is allocated for a dot. */
    private inner class Lamp {
        var cr = 0f; var cg = 0f; var cb = 0f; var gloss = 0f; var da = 0f; var dv = 0f
        private var sr = 0f; private var sg = 0f; private var sb = 0f; private var sa = 0f
        fun clear() { sr = 0f; sg = 0f; sb = 0f; sa = 0f }
        fun dot(n: Int): Int {
            if (sa <= 0f) return 0
            val k = 255 / sa
            return ((sa / n * 255 + .5f).toInt() shl 24) or ((sr * k + .5f).toInt() shl 16) or ((sg * k + .5f).toInt() shl 8) or (sb * k + .5f).toInt()
        }

        /** The skin at angle [a] and height [y] (0 rim, [SPLIT] foot, above it the inside); [lean]: how it leans and shines, too. */
        fun skin(s: Skin, level: Int, a: Float, y: Float, lean: Boolean, colour: Boolean = true) {
            val w = s.w shr level; val h = max(1, s.h shr level)
            var fx = (a / TAU + .5f); fx = (fx - kotlin.math.floor(fx)) * w - .5f
            val fy = min(h - 1f, max(0f, y * h - .5f))
            val x0f = kotlin.math.floor(fx); val kx = fx - x0f; var x0 = x0f.toInt(); if (x0 < 0) x0 += w
            val x1 = if (x0 + 1 >= w) 0 else x0 + 1
            val y0 = fy.toInt(); val ky = fy - y0; val y1 = min(h - 1, y0 + 1)
            val p = (1 - kx) * (1 - ky) / 255; val q = kx * (1 - ky) / 255; val t = (1 - kx) * ky / 255; val v = kx * ky / 255
            val i0 = y0 * w; val i1 = y1 * w
            if (colour) {
                val c = s.colour[level]; val e = c[i0 + x0]; val g = c[i0 + x1]; val m = c[i1 + x0]; val o = c[i1 + x1]
                cr = (e shr 16 and 255) * p + (g shr 16 and 255) * q + (m shr 16 and 255) * t + (o shr 16 and 255) * v
                cg = (e shr 8 and 255) * p + (g shr 8 and 255) * q + (m shr 8 and 255) * t + (o shr 8 and 255) * v
                cb = (e and 255) * p + (g and 255) * q + (m and 255) * t + (o and 255) * v
            }
            if (lean) {
                val c = s.lean[level]; val e = c[i0 + x0]; val g = c[i0 + x1]; val m = c[i1 + x0]; val o = c[i1 + x1]
                val x = ((e shr 16 and 255) * p + (g shr 16 and 255) * q + (m shr 16 and 255) * t + (o shr 16 and 255) * v) * 2 - 1
                val z = ((e shr 8 and 255) * p + (g shr 8 and 255) * q + (m shr 8 and 255) * t + (o shr 8 and 255) * v) * 2 - 1
                gloss = (e and 255) * p + (g and 255) * q + (m and 255) * t + (o and 255) * v
                da = abs(x) * x * 3; dv = abs(z) * z * 3
            }
        }

        /** Its own colour in the room's light: a big soft window at the left, a thin one at the right, pale walls. */
        fun light(gl: Float, nx0: Float, ny0: Float, nz0: Float, shade: Float, win: Float, alpha: Float = 1f) {
            val len = 1 / sqrt(nx0 * nx0 + ny0 * ny0 + nz0 * nz0)
            val nx = nx0 * len; val ny = ny0 * len; val nz = nz0 * len
            val k = (nx * -.5866f + ny * .5377f + nz * .6062f) * .5f + .5f
            val q = max(0f, nx * .9806f + ny * .109f + nz * .1634f)
            val lit = ss(.12f, .98f, k); val add = .09f * q * q; val under = mix(.86f, 1f, ss(-.9f, .2f, ny))
            val nv0 = ny * eyeY + nz * eyeZ; val nv = min(1f, max(0f, nv0)); val m = 1 - nv; val m2 = m * m
            val fres = (.035f + .6f * m2 * m2 * m) * gl * mix(1f, shade, .6f)
            // its own colour deepens in the shade, instead of going grey
            val z = ss(.05f, .75f, k * shade); val up = mix(1.12f, 1f, z) * shade * under
            var rr = mix(cr * cr * 1.06f, cr, z) * up * (mix(.4f, 1.05f, lit) + add)
            var gg = mix(cg * cg * 1.06f, cg, z) * up * (mix(.385f, 1.035f, lit) + add)
            var bb = mix(cb * cb * 1.06f, cb, z) * up * (mix(.41f, 1.01f, lit) + add)
            if (gl > .02f) {
                val ry = 2 * nv0 * ny - eyeY; val rx = 2 * nv0 * nx; val rz = 2 * nv0 * nz - eyeZ
                val az = turnOf(rx, rz); val el = archOf(ry); val e = mix(.5f, .018f, ss(.2f, .9f, gl))
                var w = ss(-1.5f - e, -1.5f + e, az)
                if (w > 0) { w *= (1 - ss(-.92f - e, -.92f + e, az)); if (w > 0) w *= ss(-.62f - e, -.62f + e, el) * (1 - ss(.78f - e, .78f + e, el)) * (.5f + .5f * ss(-.6f, .7f, el)) }
                var s = ss(1.42f - e, 1.42f + e, az)
                if (s > 0) s *= (1 - ss(1.6f - e, 1.62f + e, az)) * ss(-.5f - e, -.5f + e, el) * (1 - ss(.9f - e, .9f + e, el))
                val room = (w * win + s * win * .3f + mix(.35f, 1.1f, ss(-.5f, .9f, el))) * fres
                rr += room; gg += room * .99f; bb += room * .97f
            }
            sr += min(1f, max(0f, rr)) * alpha; sg += min(1f, max(0f, gg)) * alpha; sb += min(1f, max(0f, bb)) * alpha; sa += alpha
        }
    }

    private fun level(s: Skin) = (ln(max(1f, px / many * s.w / TAU)) / ln(2f)).roundToInt().coerceIn(0, s.colour.size - 1)

    private val wall = Sheet(f.x - f.half * 1.1f, f.top, f.half * 2.2f, f.h + 1)
    /** For each dot of the wall: its height on it, its angle, how the wall leans there, how much light gets to it, and the angle's sine. */
    private val known = if (kept) FloatArray(wall.w * wall.h * 5) else null

    /** Which place of the wall the dot at ([x], [y]) shows. */
    private fun place(x: Float, y: Float, to: FloatArray, i: Int) {
        var u = min(1f, max(0f, (y - deep * .8f) / tall)); var s: Float
        for (n in 0 until 9) { s = min(1f, max(-1f, x / width(u))); u = mix(u, min(1f, max(0f, (y - mix(deep, bend, u) * sqrt(1 - s * s)) / tall)), .8f) }
        s = min(.9995f, max(-.9995f, x / width(u)))
        val hollow = if (u in .05f.. .95f) max(0f, (width(u - .05f) + width(u + .05f)) * .5f - width(u)) else 0f
        to[i] = u; to[i + 1] = asin(s); to[i + 4] = s
        to[i + 2] = (width(u + .008f) - width(u - .008f)) / (min(1f, u + .008f) - max(0f, u - .008f)) / tall
        to[i + 3] = (1 - min(.45f, hollow * 5)) * mix(1f, .8f, ss(.84f, 1f, u)) * mix(.86f, 1f, ss(0f, .03f, u))
    }

    init {
        if (known != null) IntStream.range(0, wall.h).parallel().forEach { j -> for (i in 0 until wall.w) place(((i + .5f) / r + wall.bx - f.x) * one, ((j + .5f) / r + wall.by - f.top) * one, known, (j * wall.w + i) * 5) }
    }

    fun wall(spin: Float): Shader? {
        val s = skin ?: return null; val lv = level(s)
        return wall.fill { n, x, y, l ->
            if (abs(x) < 1.07f) {
                val g = known ?: FloatArray(5).also { place(x, y, it, 0) }; val i = if (known != null) n * 5 else 0
                val a = g[i + 1]; val sn = g[i + 4]; val cs = sqrt(1 - sn * sn)
                l.skin(s, lv, a + spin, min(.994f, max(.004f, g[i])) * SPLIT, lean = true)
                val v = min(2.2f, max(-2.2f, g[i + 2] + l.dv))
                l.light(l.gloss, sn - cs * l.da, v, cs + sn * l.da, g[i + 3], 4.2f)
            }
        }
    }

    /** How much its glaze shines near the rim. */
    private fun shine(l: Lamp, s: Skin, lv: Int, a: Float): Float { l.skin(s, lv, a, .1f * SPLIT, lean = true, colour = false); return l.gloss }

    private val inside = Sheet(f.x - f.half, f.top - f.ry, f.half * 2, f.ry * 2)
    fun inside(spin: Float): Shader? {
        val s = skin ?: return null; val lv = level(s)
        return inside.fill { _, x, y, l ->
            // most of it lies under the coffee
            if (kept && y > deep * .3f && abs(x) < .8f || x * x + (y / deep).pow(2) > 1.1f) return@fill
            val sn = min(.999f, max(-.999f, x)); val c = sqrt(1 - sn * sn); val v = max(0f, y + deep * c); val a = PIf - asin(sn)
            val g = shine(l, s, lv, 0f) * .8f
            l.skin(s, lv, a + spin, SPLIT + (1 - SPLIT) * min(.98f, max(.02f, v / INNER)), lean = false)
            l.light(g, -sn, .12f, c, mix(1f, .62f, ss(0f, .34f, v)), 6f)
        }
    }

    private val rim = Sheet(f.x - f.half * 1.03f, f.top - f.ry * 1.05f, f.half * 2.06f, f.ry * 2.1f, if (kept) 1 else 2)
    private var ring: Shader? = null
    /** The same all round: painted once. */
    fun rim(): Shader? = ring ?: ringed().also { ring = it }
    private fun ringed(): Shader? {
        val s = skin ?: return null; val lv = level(s); val c = shape.ring
        return rim.fill { _, x, y, l ->
            val so = len(x / 1.012f, y / (deep * 1.03f)); val si = len(x / (1 - f.wall), y / (deep * (1 - f.wall * 1.7f)))
            if (so > 1.06f || si < .94f) return@fill
            val t = min(1f, max(0f, (si - 1) / max(1e-4f, si - so))) * 2 - 1; val a = atan2(x, y / deep)
            val g = shine(l, s, lv, 0f) * .8f
            l.cr = (c shr 16 and 255) / 255f; l.cg = (c shr 8 and 255) / 255f; l.cb = (c and 255) / 255f
            l.light(g, sin(a) * t, sqrt(max(0f, 1 - t * t)) + .12f, cos(a) * t, 1f, 11f)
        }
    }

    /** The handle along the curve [bow] (four points, dp), [thick] half as thick as it is. */
    fun handle(bow: FloatArray, thick: Float): Shader? {
        val s = skin ?: return null; val lv = level(s)
        val pad = thick * 2.6f; val xs = floatArrayOf(bow[0], bow[2], bow[4], bow[6]); val ys = floatArrayOf(bow[1], bow[7])
        val x0 = xs.min() - pad; val y0 = ys.min() - pad * 1.4f
        val sheet = Sheet(x0, y0, xs.max() + pad - x0, ys.max() + pad * 1.4f - y0)
        val n = 40; val line = FloatArray(n * 2 + 2) { i ->
            val t = (i / 2) / n.toFloat(); val m = 1 - t; val k = i % 2
            (m * m * m * bow[k] + 3 * m * m * t * bow[2 + k] + 3 * m * t * t * bow[4 + k] + t * t * t * bow[6 + k] - if (k == 0) f.x else f.top) * one
        }
        val high = f.h * one; val th = thick * one
        return sheet.fill { _, x, y, l ->
            var best = 9f; var at = 0f; var nx = 0f; var ny = 0f
            for (i in 1..n) {
                val qx = line[i * 2 - 2]; val qy = line[i * 2 - 1]; val ax = line[i * 2] - qx; val ay = line[i * 2 + 1] - qy
                val k = min(1f, max(0f, ((x - qx) * ax + (y - qy) * ay) / max(1e-9f, ax * ax + ay * ay))); val cx = qx + ax * k; val cy = qy + ay * k
                val d = len(x - cx, y - cy); if (d < best) { best = d; at = i / n.toFloat(); nx = cx; ny = cy }
            }
            val hw = th * mix(1.12f, .94f, ss(0f, .25f, at) * (1 - ss(.8f, 1f, at))); val t = best / hw
            if (t <= 1 + px / hw) {
                val ox = (x - nx) / max(best, 1e-5f); val oy = (y - ny) / max(best, 1e-5f); val z = sqrt(max(0f, 1 - t * t))
                l.skin(s, lv, 1.2f + t * .35f * (if (ox < 0) -1 else 1) + at * .8f, min(.994f, max(.004f, min(1f, max(.02f, y / high)))) * SPLIT, lean = true)
                val sh = mix(.62f, 1f, ss(0f, .16f, at)) * mix(1f, .7f, ss(.86f, 1f, at)) * mix(1f, .86f, ss(.2f, 1f, if (ox < 0) t else 0f))
                val cover = min(1f, max(0f, (1 - t) * hw / px + .5f))
                if (cover > 0) l.light(l.gloss, ox * t, -oy * t, z, sh, 4.2f, cover)
            }
        }
    }

    private companion object {
        fun len(x: Float, y: Float) = sqrt(x * x + y * y)

        /** atan2 and asin, near enough for a window's reflection and several times faster. */
        fun turnOf(y: Float, x: Float): Float {
            val ax = abs(x); val ay = abs(y); val hi = max(ax, ay); if (hi < 1e-9f) return 0f
            val z = min(ax, ay) / hi; val s = z * z
            var a = ((-.0464964749f * s + .15931422f) * s - .327622764f) * s * z + z
            if (ay > ax) a = PIf / 2 - a
            if (x < 0) a = PIf - a
            return if (y < 0) -a else a
        }
        fun archOf(v: Float): Float { val s = min(1f, max(-1f, v)); return turnOf(s, sqrt(1 - s * s)) }
    }
}
