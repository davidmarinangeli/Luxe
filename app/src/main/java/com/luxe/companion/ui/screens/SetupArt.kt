package com.luxe.companion.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LuxeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The setup guide's stage: small 3D scenes drawn with plain Canvas calls (no GPU 3D, no assets),
 * light enough for the Snapdragon 625. An orthographic camera looks down at [Scene.pitch] and
 * turns around the vertical axis; boxes, cylinders, knobs and spheres are shaded with one light
 * from the upper left, in the app's materials: brushed steel (the same stops as the knobs),
 * black glass, clear glass, water, white ceramic. Everything stands on a slowly turning steel
 * plate. World units: plate top at y = 0, y up, z towards the viewer.
 */

/** What the stage draws for a step. */
internal enum class Art { MACHINE, LEVEL, TAPE, WASH, STRIP, HD, FILTER, DATE, TANK, BEANS, LOCK, FLUSH, READY }

internal enum class Mat { STEEL, DARK, WHITE, GLASS, AMBER, WATER, BEAN }

private fun rad(d: Float) = d * PI.toFloat() / 180f
private fun hex(v: Long, a: Float = 1f) = Color(v).copy(alpha = a)
private fun shadeColor(col: Color, b: Float) = Color(
    (col.red * b).coerceIn(0f, 1f), (col.green * b).coerceIn(0f, 1f), (col.blue * b).coerceIn(0f, 1f), col.alpha,
)

/** Brushed stops, as in Components.steelDisc (design/luxe.css .steel). */
private val SteelStops = listOf(
    hex(0xFFF6F7F8), hex(0xFF8B9197), hex(0xFFECEEF0), hex(0xFF6C7278),
    hex(0xFFE2E5E8), hex(0xFF9299A0), hex(0xFFF6F7F8),
)

/** Across a vertical cylinder: dark edge, bright streak left of centre, soft return on the right. */
private val SteelSide = arrayOf(
    0f to hex(0xFF5E6469), .16f to hex(0xFFD2D6DA), .28f to hex(0xFFFFFFFF), .40f to hex(0xFFB4BAC0),
    .62f to hex(0xFF6E747A), .82f to hex(0xFFC8CDD2), 1f to hex(0xFF6A7076),
)
private val DarkSide = arrayOf(
    0f to hex(0xFF0B0D0F), .24f to hex(0xFF3A4047), .31f to hex(0xFF5D646D), .5f to hex(0xFF1E2226),
    .85f to hex(0xFF0E1012), 1f to hex(0xFF262A2F),
)
private val WhiteSide = arrayOf(
    0f to hex(0xFFA2A7AC), .22f to hex(0xFFF3F4F5), .32f to hex(0xFFFFFFFF), .6f to hex(0xFFD8DBDE),
    .9f to hex(0xFF9DA2A7), 1f to hex(0xFFB9BDC2),
)

internal val OrangeDot = Color(0xFFF08A24)
private val BeanBrown = Color(0xFF6E4527)
private val StripGreen = Color(0xFF86B79A)

internal class Scene(
    val d: DrawScope, val c: LuxeColors, private val tm: TextMeasurer, private val u: Float,
    yawDeg: Float, pitchDeg: Float, private val k: Float, private val ox: Float, private val oy: Float,
) {
    private val yc = cos(rad(yawDeg))
    private val ys = sin(rad(yawDeg))
    val pc = cos(rad(pitchDeg))
    val ps = sin(rad(pitchDeg))

    /** 1 dp in stage units. */
    val dp1 = with(d) { 1.dp.toPx() } / u

    // Light from the upper left, a little in front, fixed to the camera.
    private val lx = -.45f
    private val ly = .78f
    private val lz = .44f

    fun p(x: Float, y: Float, z: Float): Offset {
        val x1 = x * yc - z * ys
        val z1 = x * ys + z * yc
        return Offset(ox + x1 * k, oy + (-y * pc + z1 * ps) * k)
    }

    fun facing(nx: Float, ny: Float, nz: Float): Boolean = ny * ps + (nx * ys + nz * yc) * pc > 1e-3f

    fun light(nx: Float, ny: Float, nz: Float): Float {
        val nx1 = nx * yc - nz * ys
        val nz1 = nx * ys + nz * yc
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        val dot = (nx1 * lx + ny * ly + nz1 * lz) / len
        return .34f + .72f * max(0f, dot)
    }

    private val glassEdge get() = if (c.isLight) hex(0xFF283440, .38f) else hex(0xFFFFFFFF, .5f)
    val waterCol get() = if (c.isLight) hex(0xFF5E9BD0, .42f) else hex(0xFF7FB4DC, .40f)

    /* ---------- boxes and frustums ---------- */

    /**
     * Box centred on (x, y, z). [ry] turns it around its own vertical axis (degrees, local +z goes to
     * (sin, cos)). [top] scales the top face (a frustum: hopper). Glass draws its back faces, then
     * [inside], then its front faces.
     */
    fun box(
        x: Float, y: Float, z: Float, w: Float, h: Float, dd: Float, mat: Mat,
        ry: Float = 0f, top: Float = 1f, a: Float = 1f, inside: (() -> Unit)? = null, topMat: Mat? = null,
    ) {
        if (a <= .01f) return
        val cr = cos(rad(ry))
        val sr = sin(rad(ry))
        val wx = FloatArray(8)
        val wy = FloatArray(8)
        val wz = FloatArray(8)
        for (i in 0 until 8) {
            val xb = i shr 2 and 1
            val yb = i shr 1 and 1
            val zb = i and 1
            val s = if (yb == 1) top else 1f
            val lx0 = (xb - .5f) * w * s
            val lz0 = (zb - .5f) * dd * s
            wx[i] = x + lx0 * cr + lz0 * sr
            wy[i] = y + (yb - .5f) * h
            wz[i] = z - lx0 * sr + lz0 * cr
        }
        val faces = FACES
        fun normal(f: IntArray): FloatArray {
            val ax = wx[f[1]] - wx[f[0]]; val ay = wy[f[1]] - wy[f[0]]; val az = wz[f[1]] - wz[f[0]]
            val bx = wx[f[3]] - wx[f[0]]; val by = wy[f[3]] - wy[f[0]]; val bz = wz[f[3]] - wz[f[0]]
            var nx = ay * bz - az * by
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val fcx = f.sumOf { wx[it].toDouble() }.toFloat() / 4 - x
            val fcy = f.sumOf { wy[it].toDouble() }.toFloat() / 4 - y
            val fcz = f.sumOf { wz[it].toDouble() }.toFloat() / 4 - z
            if (nx * fcx + ny * fcy + nz * fcz < 0) { nx = -nx; ny = -ny; nz = -nz }
            return floatArrayOf(nx, ny, nz)
        }
        fun drawFace(f: IntArray, n: FloatArray, back: Boolean) {
            val pts = f.map { p(wx[it], wy[it], wz[it]) }
            val path = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1..3) lineTo(pts[i].x, pts[i].y); close() }
            val isTop = n[1] > .5f * sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
            val m = if (isTop && topMat != null) topMat else mat
            faceFill(path, pts, m, light(n[0], n[1], n[2]), if (back) a * .6f else a)
        }
        val ns = faces.map { normal(it) }
        if (mat == Mat.GLASS) {
            faces.forEachIndexed { i, f -> if (!facing(ns[i][0], ns[i][1], ns[i][2])) drawFace(f, ns[i], back = true) }
            inside?.invoke()
        }
        faces.forEachIndexed { i, f -> if (facing(ns[i][0], ns[i][1], ns[i][2])) drawFace(f, ns[i], back = false) }
    }

    private fun faceFill(path: Path, pts: List<Offset>, m: Mat, b: Float, a: Float) {
        when (m) {
            Mat.STEEL -> {
                d.drawPath(path, Brush.linearGradient(SteelStops.map { shadeColor(it, .55f + .5f * b).copy(alpha = a) }, pts[0], pts[2]))
                d.drawPath(path, hex(0xFFFFFFFF, .35f * a * b), style = Stroke(.7f * dp1))
            }
            Mat.DARK -> {
                d.drawPath(path, Brush.linearGradient(listOf(lerp(hex(0xFF0F1114), hex(0xFF3B4148), b - .2f), lerp(hex(0xFF07080A), hex(0xFF1D2125), b)).map { it.copy(alpha = a) }, pts[0], pts[2]))
                d.drawPath(path, hex(0xFFFFFFFF, .16f * a), style = Stroke(.6f * dp1))
            }
            Mat.WHITE -> {
                d.drawPath(path, Brush.linearGradient(listOf(lerp(hex(0xFFA6ABB0), hex(0xFFFFFFFF), b), lerp(hex(0xFF9AA0A5), hex(0xFFE9EBED), b)).map { it.copy(alpha = a) }, pts[0], pts[2]))
                d.drawPath(path, hex(0xFFFFFFFF, .5f * a), style = Stroke(.6f * dp1))
            }
            Mat.GLASS -> {
                d.drawPath(path, Brush.linearGradient(listOf(hex(0xFFFFFFFF, (.14f * b) * a), hex(0xFFFFFFFF, .03f * a)), pts[0], pts[2]))
                d.drawPath(path, glassEdge.copy(alpha = glassEdge.alpha * a), style = Stroke(.8f * dp1))
            }
            Mat.AMBER -> d.drawPath(path, shadeColor(c.acc, .7f + .4f * b).copy(alpha = a))
            Mat.WATER -> d.drawPath(path, waterCol.copy(alpha = waterCol.alpha * a * (.8f + .3f * b)))
            Mat.BEAN -> d.drawPath(path, shadeColor(BeanBrown, .55f + .6f * b).copy(alpha = a))
        }
    }

    /* ---------- vertical cylinders and cones ---------- */

    private fun stops(m: Mat, a: Float): Array<Pair<Float, Color>> = when (m) {
        Mat.STEEL -> SteelSide.map { it.first to it.second.copy(alpha = a) }.toTypedArray()
        Mat.DARK -> DarkSide.map { it.first to it.second.copy(alpha = a) }.toTypedArray()
        Mat.WHITE -> WhiteSide.map { it.first to it.second.copy(alpha = a) }.toTypedArray()
        Mat.WATER -> arrayOf(0f to waterCol.copy(alpha = waterCol.alpha * a * 1.3f), .3f to waterCol.copy(alpha = waterCol.alpha * a * .7f), 1f to waterCol.copy(alpha = waterCol.alpha * a * 1.2f))
        Mat.AMBER -> arrayOf(0f to shadeColor(c.acc, .6f).copy(alpha = a), .3f to shadeColor(c.acc, 1.15f).copy(alpha = a), 1f to shadeColor(c.acc, .55f).copy(alpha = a))
        Mat.BEAN -> arrayOf(0f to shadeColor(BeanBrown, .5f).copy(alpha = a), .3f to shadeColor(BeanBrown, 1.1f).copy(alpha = a), 1f to shadeColor(BeanBrown, .45f).copy(alpha = a))
        Mat.GLASS -> arrayOf(
            0f to hex(0xFFFFFFFF, .26f * a), .07f to hex(0xFFFFFFFF, .05f * a), .2f to hex(0xFFFFFFFF, .32f * a),
            .26f to hex(0xFFFFFFFF, .05f * a), .84f to hex(0xFFFFFFFF, .04f * a), .94f to hex(0xFFFFFFFF, .24f * a), 1f to hex(0xFFFFFFFF, .08f * a),
        )
    }

    private fun ellRect(o: Offset, r: Float) = Rect(o.x - r * k, o.y - r * ps * k, o.x + r * k, o.y + r * ps * k)

    /** Silhouette of a cone/cylinder from [y] to [y]+[h]; [openTop] follows the rim's front half. */
    private fun sidePath(x: Float, y: Float, z: Float, r0: Float, r1: Float, h: Float, openTop: Boolean): Path {
        val b = p(x, y, z)
        val t = p(x, y + h, z)
        return Path().apply {
            if (openTop) {
                moveTo(t.x - r1 * k, t.y)
                arcTo(ellRect(t, r1), 180f, -180f, false)
            } else {
                moveTo(b.x - r0 * k, b.y)
                lineTo(t.x - r1 * k, t.y)
                lineTo(t.x + r1 * k, t.y)
            }
            lineTo(b.x + r0 * k, b.y)
            arcTo(ellRect(b, r0), 0f, 180f, false)
            close()
        }
    }

    /**
     * Vertical cylinder or cone (radius [r0] at the bottom, [r1] at the top). Closed: a cap in
     * [cap] (steel caps are brushed discs that turn with [spin]). [open]: a vessel, drawn back
     * wall → [inside] → front wall.
     */
    fun cyl(
        x: Float, y: Float, z: Float, r0: Float, h: Float, mat: Mat,
        r1: Float = r0, a: Float = 1f, spin: Float = 0f, cap: Mat? = mat, open: Boolean = false, inside: (() -> Unit)? = null,
    ) {
        if (a <= .01f) return
        val b = p(x, y, z)
        val t = p(x, y + h, z)
        val rm = max(r0, r1) * k
        val side = Brush.horizontalGradient(*stops(mat, a), startX = b.x - rm, endX = b.x + rm)
        if (open) {
            // Back wall: the inside of the rim, seen over the front.
            val back = Path().apply { addOval(ellRect(t, r1)) }
            when (mat) {
                Mat.GLASS -> {
                    d.drawPath(sidePath(x, y, z, r0, r1, h, false), hex(0xFFFFFFFF, .05f * a))
                    d.drawPath(back, hex(0xFFFFFFFF, .05f * a))
                }
                else -> d.drawPath(back, Brush.verticalGradient(listOf(shadeColor(stops(mat, a)[1].second, .55f), stops(mat, a)[3].second), t.y - r1 * ps * k, t.y + r1 * ps * k))
            }
            inside?.invoke()
            d.drawPath(sidePath(x, y, z, r0, r1, h, true), side)
            d.drawOval(if (mat == Mat.GLASS) glassEdge.copy(alpha = glassEdge.alpha * a) else hex(0xFFFFFFFF, .7f * a), ellRect(t, r1).topLeft, ellRect(t, r1).size, style = Stroke(.9f * dp1))
            if (mat == Mat.GLASS) d.drawPath(sidePath(x, y, z, r0, r1, h, true), glassEdge.copy(alpha = glassEdge.alpha * a * .8f), style = Stroke(.8f * dp1))
            return
        }
        d.drawPath(sidePath(x, y, z, r0, r1, h, false), side)
        val rect = ellRect(t, r1)
        when (cap) {
            null -> Unit
            Mat.STEEL -> d.withTransform({ scale(1f, ps, t); rotate(spin, t) }) {
                drawCircle(Brush.sweepGradient(SteelStops.map { it.copy(alpha = a) }, t), r1 * k, t)
            }
            Mat.DARK -> d.drawOval(Brush.radialGradient(listOf(hex(0xFF3A3F45, a), hex(0xFF0E1012, a)), Offset(t.x - r1 * k * .3f, t.y - r1 * ps * k * .4f), r1 * k * 1.3f), rect.topLeft, rect.size)
            Mat.WHITE -> d.drawOval(Brush.radialGradient(listOf(hex(0xFFFFFFFF, a), hex(0xFFD6D9DC, a)), Offset(t.x - r1 * k * .3f, t.y), r1 * k * 1.4f), rect.topLeft, rect.size)
            else -> d.drawOval(stops(cap, a)[1].second, rect.topLeft, rect.size)
        }
        d.drawOval(hex(0xFFFFFFFF, (if (cap == Mat.DARK) .22f else .55f) * a), rect.topLeft, rect.size, style = Stroke(.7f * dp1))
    }

    /** Liquid in a cone vessel ([r0] bottom → [r1] at full height [h]) filled to [level]. */
    fun liquid(x: Float, y: Float, z: Float, r0: Float, r1: Float, h: Float, level: Float, col: Mat = Mat.WATER, a: Float = 1f) {
        if (level <= .2f) return
        val rl = r0 + (r1 - r0) * (level / h)
        cyl(x, y, z, r0, level, col, r1 = rl, a = a, cap = null)
        val t = p(x, y + level, z)
        val rect = ellRect(t, rl)
        d.drawOval(if (col == Mat.WATER) waterCol.copy(alpha = waterCol.alpha * a * 1.25f) else shadeColor(BeanBrown, .9f).copy(alpha = a), rect.topLeft, rect.size)
        d.drawOval(hex(0xFFFFFFFF, .35f * a), rect.topLeft, rect.size, style = Stroke(.6f * dp1))
    }

    /* ---------- discs, knobs, balls ---------- */

    /** Points of a circle in the plane facing local +z after a yaw of [ry]. */
    private fun ringPts(x: Float, y: Float, z: Float, r: Float, ry: Float, n: Int = 32): List<Offset> {
        val cr = cos(rad(ry)); val sr = sin(rad(ry))
        return List(n) { i ->
            val a = 2 * PI.toFloat() * i / n
            val lx0 = cos(a) * r
            val ly0 = sin(a) * r
            p(x + lx0 * cr, y + ly0, z - lx0 * sr)
        }
    }

    private fun poly(pts: List<Offset>) = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y); close() }

    /**
     * Knob on a front face: a steel disc of radius [r] standing out [depth] towards local +z,
     * with an amber tick at [tickDeg] (0 = up, clockwise) and an optional amber [glow] ring.
     */
    fun knob(x: Float, y: Float, z: Float, r: Float, depth: Float, ry: Float = 0f, tickDeg: Float? = null, glow: Float = 0f) {
        val cr = cos(rad(ry)); val sr = sin(rad(ry))
        val nx = sr; val nz = cr
        val rings = 6
        for (i in 0..rings) {
            val f = i / rings.toFloat()
            val pts = ringPts(x + nx * depth * f, y, z + nz * depth * f, r, ry)
            val col = lerp(hex(0xFF33383E), hex(0xFF8B9197), f)
            d.drawPath(poly(pts), col)
        }
        val fx = x + nx * depth; val fz = z + nz * depth
        val face = poly(ringPts(fx, y, fz, r, ry))
        val cen = p(fx, y, fz)
        d.drawPath(face, Brush.sweepGradient(SteelStops, cen))
        d.drawPath(face, Brush.radialGradient(listOf(hex(0xFFFFFFFF, .35f), hex(0xFFFFFFFF, 0f)), Offset(cen.x - r * k * .35f, cen.y - r * k * .35f), r * k))
        d.drawPath(face, hex(0xFFFFFFFF, .7f), style = Stroke(.8f * dp1))
        // Dark centre, as the app's knobs (.core).
        val core = poly(ringPts(fx, y, fz + .01f, r * .52f, ry))
        d.drawPath(core, Brush.radialGradient(listOf(hex(0xFF3A3F45), hex(0xFF121416)), Offset(cen.x - r * k * .2f, cen.y - r * k * .2f), r * k * .7f))
        if (tickDeg != null) {
            val a = rad(tickDeg - 90f)
            val i0 = r * .62f; val i1 = r * .9f
            val p0 = p(fx + cos(a) * i0 * cr, y - sin(a) * i0, fz - cos(a) * i0 * sr)
            val p1 = p(fx + cos(a) * i1 * cr, y - sin(a) * i1, fz - cos(a) * i1 * sr)
            d.drawLine(c.acc, p0, p1, 2.2f * dp1, StrokeCap.Round)
        }
        if (glow > .01f) d.drawPath(poly(ringPts(fx, y, fz, r + 1.6f, ry)), c.acc.copy(alpha = glow), style = Stroke(2f * dp1))
    }

    /** Shiny sphere (bubbles, dots, beads). */
    fun ball(x: Float, y: Float, z: Float, r: Float, col: Color, a: Float = 1f) {
        val o = p(x, y, z)
        val rr = r * k
        d.drawCircle(Brush.radialGradient(listOf(lerp(col, Color.White, .65f).copy(alpha = a), col.copy(alpha = a), shadeColor(col, .55f).copy(alpha = a)), Offset(o.x - rr * .35f, o.y - rr * .4f), rr * 1.5f), rr, o)
    }

    /** Glow light (LEDs, amber dot). */
    fun glow(x: Float, y: Float, z: Float, r: Float, col: Color, a: Float = 1f) {
        val o = p(x, y, z)
        d.drawCircle(Brush.radialGradient(listOf(col.copy(alpha = .55f * a), col.copy(alpha = 0f)), o, r * k * 2.6f), r * k * 2.6f, o)
        d.drawCircle(lerp(col, Color.White, .4f).copy(alpha = a), r * k, o)
    }

    /** Soft contact shadow on the plane y. */
    fun shadow(x: Float, z: Float, rx: Float, rz: Float = rx, a: Float = .5f, y: Float = 0f) {
        val o = p(x, y, z)
        val sa = if (c.isLight) a * .45f else a
        d.withTransform({ scale(1f, ps * rz / rx, o) }) {
            drawCircle(Brush.radialGradient(0f to hex(0xFF000000, sa), .55f to hex(0xFF000000, sa * .55f), 1f to hex(0xFF000000, 0f), center = o, radius = rx * k), rx * k, o)
        }
    }

    /** The turntable every scene stands on: steel rim, dark inset, tick marks that turn with the camera. */
    fun plate(r: Float = 31f, y: Float = 0f) {
        cyl(0f, y - 3f, 0f, r, 3f, Mat.STEEL, cap = null)
        val t = p(0f, y, 0f)
        d.withTransform({ scale(1f, ps, t) }) {
            drawCircle(Brush.sweepGradient(SteelStops, t), r * k, t)
            val inner = if (c.isLight) listOf(hex(0xFFF5F6F7), hex(0xFFD3D7DB)) else listOf(hex(0xFF2E3338), hex(0xFF0E1012))
            drawCircle(Brush.radialGradient(inner, Offset(t.x - r * k * .25f, t.y - r * k * .35f), r * k * 1.3f), (r - 2.4f) * k, t)
        }
        for (i in 0 until 48) {
            val a = 2 * PI.toFloat() * i / 48
            val long = i % 4 == 0
            val r0 = r - 3.4f - (if (long) 1.6f else 0f)
            val p0 = p(sin(a) * r0, y, cos(a) * r0)
            val p1 = p(sin(a) * (r - 3.2f), y, cos(a) * (r - 3.2f))
            d.drawLine(c.tick.copy(alpha = c.tick.alpha * (if (long) .9f else .5f)), p0, p1, .8f * dp1)
        }
    }

    /** Text centred on a world point, [sp] at the final scale. */
    fun label(s: String, x: Float, y: Float, z: Float, sp: Float, col: Color, bold: Boolean = true, glowCol: Color? = null) {
        val o = p(x, y, z)
        text(s, o, sp, col, bold, glowCol)
    }

    fun text(s: String, o: Offset, sp: Float, col: Color, bold: Boolean = true, glowCol: Color? = null) {
        // Laid out at its real size and drawn under an inverse scale: tiny scaled fonts space badly.
        val style = TextStyle(color = col, fontFamily = DmSans, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, fontSize = sp.sp)
        val r = tm.measure(s, style)
        if (glowCol != null) {
            val gr = r.size.width * .75f / u
            d.drawCircle(Brush.radialGradient(listOf(glowCol.copy(alpha = .28f), glowCol.copy(alpha = 0f)), o, gr), gr, o)
        }
        d.withTransform({ scale(1f / u, 1f / u, o) }) {
            drawText(r, topLeft = Offset(o.x - r.size.width / 2f, o.y - r.size.height / 2f))
        }
    }

    /** Polyline through world points. */
    fun line3(pts: List<FloatArray>, col: Color, w: Float = 1.2f, dash: Boolean = false) {
        val path = Path()
        pts.forEachIndexed { i, q -> val o = p(q[0], q[1], q[2]); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        d.drawPath(path, col, style = Stroke(w * dp1, cap = StrokeCap.Round, pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(3f * dp1, 2.4f * dp1)) else null))
    }

    /** Arc on a horizontal circle (around the vertical axis), from [a0] to [a1] degrees (0 = towards the viewer). */
    fun arc3(x: Float, y: Float, z: Float, r: Float, a0: Float, a1: Float, col: Color, w: Float = 1.4f, dash: Boolean = false) {
        val n = 24
        line3(List(n + 1) { i -> val a = rad(a0 + (a1 - a0) * i / n); floatArrayOf(x + sin(a) * r, y, z + cos(a) * r) }, col, w, dash)
    }

    /** Rising steam above a world point. */
    fun steam(x: Float, y: Float, z: Float, t: Float, a: Float) {
        val base = p(x, y, z)
        for (i in 0..2) {
            val q = (t + i / 3f) % 1f
            val path = Path()
            val x0 = base.x + (i - 1) * 5f
            var yy = 0f
            path.moveTo(x0, base.y)
            while (yy < 24f) {
                path.lineTo(x0 + sin(yy / 4.5f + q * 6.3f + i) * 1.8f, base.y - yy)
                yy += 1.2f
            }
            d.withTransform({ translate(0f, -q * 7f) }) {
                drawPath(path, (if (c.isLight) hex(0xFF8B9197) else hex(0xFFFFFFFF)).copy(alpha = a * (1f - q) * .5f), style = Stroke(1.4f * dp1, cap = StrokeCap.Round))
            }
        }
    }

    /** A water drop with a highlight, falling (screen-aligned). */
    fun drop(x: Float, y: Float, z: Float, r: Float, a: Float) {
        val o = p(x, y, z)
        val rr = r * k
        val path = Path().apply {
            moveTo(o.x, o.y - rr * 2.3f)
            cubicTo(o.x + rr * .5f, o.y - rr, o.x + rr, o.y - rr * .3f, o.x + rr, o.y + rr * .25f)
            cubicTo(o.x + rr, o.y + rr * 1.15f, o.x - rr, o.y + rr * 1.15f, o.x - rr, o.y + rr * .25f)
            cubicTo(o.x - rr, o.y - rr * .3f, o.x - rr * .5f, o.y - rr, o.x, o.y - rr * 2.3f)
            close()
        }
        d.drawPath(path, Brush.radialGradient(listOf(hex(0xFFFFFFFF, .9f * a), waterCol.copy(alpha = .9f * a), shadeColor(waterCol, .7f).copy(alpha = a)), Offset(o.x - rr * .35f, o.y - rr * .2f), rr * 1.6f))
    }

    /** A coffee bean: dark brown ellipsoid with its crease, turned by [deg]. */
    fun bean(x: Float, y: Float, z: Float, r: Float, deg: Float, a: Float = 1f) {
        val o = p(x, y, z)
        val rx = r * k
        d.rotate(deg, o) {
            drawOval(Brush.radialGradient(listOf(shadeColor(BeanBrown, 1.5f).copy(alpha = a), BeanBrown.copy(alpha = a), shadeColor(BeanBrown, .45f).copy(alpha = a)), Offset(o.x - rx * .3f, o.y - rx * .35f), rx * 1.4f), Offset(o.x - rx, o.y - rx * .72f), Size(rx * 2f, rx * 1.44f))
            drawLine(hex(0xFF1C110A, .8f * a), Offset(o.x - rx * .7f, o.y + rx * .05f), Offset(o.x + rx * .7f, o.y - rx * .05f), .9f * dp1, StrokeCap.Round)
        }
    }

    companion object {
        /** Faces as corner indices (bit 2 = x, bit 1 = y, bit 0 = z). */
        private val FACES = listOf(
            intArrayOf(4, 6, 7, 5), intArrayOf(0, 1, 3, 2), intArrayOf(2, 3, 7, 6),
            intArrayOf(0, 4, 5, 1), intArrayOf(1, 5, 7, 3), intArrayOf(0, 2, 6, 4),
        )
    }
}

/* ============================== the machine ============================== */

/**
 * The ES601 seen from the front, built from boxes and cylinders: steel body, black glass panel
 * with the centre dial, clear bean hopper with its lid, group head, portafilter, drip tray, wand.
 * [m] scales it, [z0] moves it back. [tape] draws the shipping tape (alpha per strip).
 */
private fun Scene.machine(m: Float = 1f, z0: Float = 0f, e: Float = 1f, dialGlow: Float = 0f, tape: FloatArray? = null) {
    fun B(x: Float, y: Float, z: Float, w: Float, h: Float, dd: Float, mat: Mat, top: Float = 1f, a: Float = 1f, inside: (() -> Unit)? = null, topMat: Mat? = null) =
        box(x * m, y * m, z * m + z0, w * m, h * m, dd * m, mat, top = top, a = a, inside = inside, topMat = topMat)

    shadow(0f, z0 + 2f * m, 26f * m, 24f * m, .55f)
    // Body
    B(0f, 20f, -2f, 30f, 40f, 24f, Mat.STEEL)
    // Grind dial on the left side.
    if (facing(-1f, 0f, 0f)) knob(-15f * m, 27f * m, -2f * m + z0, 3.4f * m, 1.6f * m, ry = -90f)
    // Cup warmer ribs on top, right.
    for (i in 0..3) B(7.5f, 40.35f, -10f + i * 4.6f, 12f, .7f, 1.6f, Mat.DARK)
    // Bean hopper: clear frustum with beans, black lid.
    val hx = -6.5f; val hz = -3f
    B(hx, 47f, hz, 14f, 13f, 14f, Mat.GLASS, top = 1.22f, inside = {
        box(hx * m, 43.5f * m, hz * m + z0, 13f * m, 6f * m, 13f * m, Mat.BEAN, top = 1.09f)
        for (i in 0 until 9) bean((hx + ((i * 47) % 100) / 100f * 11f - 5.5f) * m, 46.7f * m, (hz + ((i * 71) % 100) / 100f * 11f - 5.5f) * m + z0, .95f * m, i * 41f)
    })
    B(hx, 54.3f, hz, 18.4f, 1.8f, 18.4f, Mat.DARK)
    // Front: brew bay, panel, dial, display.
    B(0f, 12.5f, 9.8f, 22f, 19f, .8f, Mat.DARK)
    B(0f, 33f, 10.1f, 27f, 9.5f, 1.2f, Mat.DARK)
    knob(3f * m, 33f * m, 10.7f * m + z0, 3f * m, 1.3f * m, tickDeg = 40f, glow = dialGlow)
    label("15", -7f * m, 33.5f * m, 10.8f * m + z0, 7f * m, c.acc, glowCol = c.acc)
    glow(10f * m, 33f * m, 10.8f * m + z0, .5f * m, c.acc, .9f)
    // Grinding cradle (left) and group head + portafilter.
    B(-9f, 24.5f, 12f, 7f, 1.4f, 4.4f, Mat.DARK)
    cyl(0f, 21.5f * m, 13f * m + z0, 4.6f * m, 3.6f * m, Mat.STEEL)
    cyl(0f, 18.6f * m, 13f * m + z0, 5f * m, 2.9f * m, Mat.STEEL, r1 = 5.3f * m, spin = 40f)
    box(0f, 19.9f * m, 22f * m + z0, 2.6f * m, 2.4f * m, 13f * m, Mat.DARK)
    ball(-3.6f * m, 20.2f * m, 16.6f * m + z0, .55f * m, OrangeDot)
    // Steam wand (right).
    cyl(11.5f * m, 7f * m, 13f * m + z0, .7f * m, 14f * m, Mat.STEEL)
    // Drip tray with its grate, and a cup.
    B(0f, 1.6f, 13f, 26f, 3.2f, 8f, Mat.STEEL, topMat = Mat.DARK)
    cyl(0f, 3.2f * m, 13.5f * m + z0, 2.6f * m, 4.6f * m, Mat.WHITE, r1 = 3.2f * m, open = true, inside = {
        liquid(0f, 3.2f * m, 13.5f * m + z0, 2.6f * m, 3.2f * m, 4.6f * m, 3.8f * m, Mat.BEAN)
    })
    // Shipping tape, peeling off.
    if (tape != null) {
        B(-11f, 21f, 10.5f, 3f, 34f, .3f, Mat.AMBER, a = tape[0] * .85f)
        B(3f, 40.5f, -2f + tape[1] * 0f, 3.2f, .3f, 25f, Mat.AMBER, a = tape[1] * .85f)
        if (facing(1f, 0f, 0f)) B(15.3f, 19f, -2f, .3f, 30f, 3.2f, Mat.AMBER, a = tape[2] * .85f)
        B(0f, 1.6f, 17.2f, 24f, 2.4f, .3f, Mat.AMBER, a = tape[3] * .85f)
    }
}

/* ============================== the scenes ============================== */

/**
 * Draws [art] in the 100 × 100 stage. [e] entrance 0 → 1, [t] the step's loop phase, [sway] a slow
 * −1…1 swing that turns the camera.
 */
internal fun DrawScope.setupArt(art: Art, c: LuxeColors, tm: TextMeasurer, u: Float, e: Float, t: Float, sway: Float, hd: Int, due: LocalDate) {
    fun scene(yaw: Float, pitch: Float = 24f, k: Float = 1f, oy: Float = 74f, ox: Float = 50f) = Scene(this, c, tm, u, yaw, pitch, k, ox, oy)
    when (art) {
        Art.MACHINE -> scene(-28f + 22f * sway, k = 1.38f, oy = 88f).run {
            plate()
            machine(dialGlow = .35f + .35f * sin(t * 2 * PI.toFloat()))
            steam(0f, 8f, 13.5f, t, e)
        }
        Art.LEVEL -> scene(-18f + 14f * sway, k = 1.3f, oy = 84f).run {
            plate()
            machine(m = .78f, z0 = -9f)
            // Spirit level: steel bar, glass vial with amber spirit, the bubble settling in the middle.
            shadow(0f, 20f, 20f, 5f, .5f)
            box(0f, 2.3f, 20f, 36f, 4.6f, 5.4f, Mat.STEEL)
            box(0f, 5.2f, 20f, 15f, 1.6f, 3.4f, Mat.GLASS, inside = { box(0f, 5.1f, 20f, 14.4f, 1.2f, 3f, Mat.AMBER, a = .55f) })
            val q = (e + t).coerceAtMost(1.6f)
            val swing = 5.5f * exp(-3.2f * q) * cos(q * 13f)
            ball(swing, 5.6f, 20f, 1f, Color.White, .95f)
            box(-2f, 6.05f, 20f, .35f, .2f, 3.5f, Mat.DARK); box(2f, 6.05f, 20f, .35f, .2f, 3.5f, Mat.DARK)
        }
        Art.TAPE -> scene(-30f + 20f * sway, k = 1.38f, oy = 88f).run {
            plate()
            val strips = FloatArray(4) { i -> 1f - ((t - .1f - i * .17f) / .2f).coerceIn(0f, 1f) }
            machine(tape = strips)
        }
        Art.WASH -> scene(-16f + 14f * sway, k = 1.32f, oy = 88f).run {
            plate()
            // Tap
            shadow(-22f, -6f, 4f, 4f, .5f)
            cyl(-22f, 0f, -6f, 2.4f, 52f, Mat.STEEL)
            box(-11f, 51f, -6f, 22f, 3.4f, 3.4f, Mat.STEEL)
            cyl(0f, 45.5f, -6f, 1.8f, 4f, Mat.STEEL)
            // Filter basket in the water
            shadow(0f, -6f, 13f, 13f, .55f)
            cyl(0f, 0f, -6f, 8.5f, 10f, Mat.STEEL, r1 = 12f, open = true, inside = {
                liquid(0f, 0f, -6f, 8.5f, 12f, 10f, 3.5f)
                val sp = (t * 2.5f) % 1f
                val o = p(0f, 3.5f, -6f)
                d.drawOval(hex(0xFFFFFFFF, (1f - sp) * .7f), Offset(o.x - (2f + sp * 7f) * 1f, o.y - (2f + sp * 7f) * ps), Size((4f + sp * 14f), (4f + sp * 14f) * ps), style = Stroke(.8f * dp1))
            })
            for (i in 0..2) {
                val q = (t * 1.4f + i / 3f) % 1f
                drop(0f, 44f - q * 38f, -6f, 1.25f, (1f - q * .4f) * e)
            }
            // Grinder: no water. A small hopper with a crossed drop over it.
            shadow(20f, 12f, 7f, 7f, .45f)
            box(20f, 6f, 12f, 9f, 10f, 9f, Mat.GLASS, top = 1.25f, inside = { box(20f, 3.5f, 12f, 8.4f, 5f, 8.4f, Mat.BEAN, top = 1.1f) })
            box(20f, 11.6f, 12f, 12f, 1.2f, 12f, Mat.DARK)
            drop(20f, 22f, 12f, 1.8f, 1f)
            val o = p(20f, 21.4f, 12f)
            d.drawCircle(c.acc, 6f, o, style = Stroke(1.6f * dp1))
            d.drawLine(c.acc, Offset(o.x - 4.2f, o.y - 4.2f), Offset(o.x + 4.2f, o.y + 4.2f), 1.6f * dp1, StrokeCap.Round)
        }
        Art.STRIP -> scene(-14f + 12f * sway, k = 1.4f, oy = 80f).run {
            plate()
            // Phases: dip (0–.32), lift and shake (.32–.5), lay it flat (.5–.58), colour (.6–.92).
            val dip = when {
                t < .14f -> t / .14f
                t < .32f -> 1f
                t < .42f -> 1f - (t - .32f) / .1f
                else -> 0f
            }
            val shake = if (t in .42f..0.52f) sin(t * 230f) * 1.4f else 0f
            val upA = 1f - ((t - .5f) / .08f).coerceIn(0f, 1f)
            val flatA = ((t - .5f) / .08f).coerceIn(0f, 1f)
            val gx = -12f; val gz = -4f
            shadow(gx, gz, 10f, 10f, .5f)
            cyl(gx, 0f, gz, 7.5f, 28f, Mat.GLASS, r1 = 9f, open = true, inside = {
                val sy = 44f - dip * 22f
                if (upA > .01f) {
                    box(gx + shake, sy, gz, 4.4f, 30f, .7f, Mat.WHITE, a = upA)
                    for (i in 0..4) {
                        val o = p(gx + shake, sy - 13f + i * 4.2f, gz + .5f)
                        d.drawRect(StripGreen.copy(alpha = upA), Offset(o.x - 1.5f, o.y - 1.4f), Size(3f, 2.8f))
                    }
                }
                liquid(gx, 0f, gz, 7.5f, 9f, 28f, 21f)
            })
            // Flat on the plate, squares turning purple up to the hardness.
            if (flatA > .01f) {
                shadow(12f, 8f, 16f, 4f, .4f * flatA)
                box(12f, .45f, 8f, 30f, .9f, 4.6f, Mat.WHITE, a = flatA)
                for (i in 0..4) {
                    val on = i < hd && t > .62f + i * .06f
                    val o = p(5f + i * 4.4f, .95f, 8f)
                    val col = if (on) StripPurple else StripGreen
                    d.drawOval(col.copy(alpha = flatA), Offset(o.x - 1.6f, o.y - 1.6f * ps * 1.6f), Size(3.2f, 3.2f * ps * 1.6f))
                }
                val ring = p(12f, 16f, 8f)
                val w = ((t - .58f) / .34f).coerceIn(0f, 1f)
                d.drawCircle(c.track, 6.5f, ring, style = Stroke(1.6f * dp1))
                d.drawArc(c.acc.copy(alpha = flatA), -90f, 360f * w, false, Offset(ring.x - 6.5f, ring.y - 6.5f), Size(13f, 13f), style = Stroke(1.8f * dp1, cap = StrokeCap.Round))
                text(if (t > .93f) hd.toString() else "1 min", ring, if (t > .93f) 13f else 8f, if (t > .93f) StripPurple else c.soft)
            }
        }
        Art.HD -> scene(-4f + 12f * sway, pitch = 16f, k = 1.22f, oy = 74f).run {
            plate()
            shadow(0f, 0f, 34f, 9f, .55f)
            box(0f, 18f, 0f, 68f, 30f, 5f, Mat.STEEL)
            box(0f, 18f, 1.5f, 63f, 25f, 3f, Mat.DARK)
            box(-14f, 18f, 3.05f, 22f, 12f, .3f, Mat.DARK)
            // hd 5 counts to the value (.15–.6), the dial is pressed (.65–.75), then held.
            val steps = 5 - hd
            val q = ((t - .15f) / .45f).coerceIn(0f, 1f)
            val v = 5 - (q * steps).toInt().coerceAtMost(steps)
            val confirmed = t > .7f
            label("hd $v", -14f, 18f, 3.3f, 17f, if (confirmed) c.acc else hex(0xFFF2EFEA), glowCol = if (confirmed) c.acc else hex(0xFFF2EFEA))
            val press = if (t in .65f..0.75f) 1f - sin((t - .65f) / .1f * PI.toFloat()) * .6f else 1f
            val pg = if (t in .65f..0.95f) 1f - (t - .65f) / .3f else 0f
            knob(15f, 18f, 3f, 8f, 3.4f * press, tickDeg = -(q * steps) * 36f, glow = if (confirmed) .5f + .5f * pg else 0f)
            if (q in .01f..0.99f) {
                val o = p(15f, 18f, 6.4f)
                d.drawArc(c.acc.copy(alpha = .8f), -150f, -60f, false, Offset(o.x - 12f, o.y - 12f), Size(24f, 24f), style = Stroke(1.6f * dp1, cap = StrokeCap.Round))
            }
            label("START BREW", 15f, 7.6f, 3.2f, 7f, hex(0xFFA9AEB4), bold = false)
            glow(-27f, 28f, 3.2f, .45f, c.acc, .8f)
        }
        Art.FILTER -> scene(-12f + 14f * sway, k = 1.4f, oy = 82f).run {
            plate()
            shadow(0f, 0f, 20f, 20f, .5f)
            val fy = 1.5f + 34f * (1f - e) + .5f * sin(t * 2 * PI.toFloat())
            cyl(0f, 0f, 0f, 15f, 22f, Mat.GLASS, r1 = 18.5f, open = true, inside = {
                // The cartridge: white body, grey cap with its date dial.
                cyl(0f, fy, 0f, 6f, 18f, Mat.WHITE)
                cyl(0f, fy + 18f, 0f, 6.5f, 3f, Mat.DARK)
                for (i in 1..5) {
                    val l = p(0f, fy + i * 3f, 6f)
                    d.drawLine(hex(0xFF9DA2A7, .7f), Offset(l.x - 6f, l.y), Offset(l.x + 6f, l.y), .6f * dp1)
                }
                for (i in 0..6) {
                    val q = (t + i / 7f) % 1f
                    ball(-3f + (i * 2.3f) % 7f + sin(q * 9f + i) * .8f, 1f + q * 12f, 2f + (i % 3) * 1.5f, .45f + (i % 3) * .2f, hex(0xFFFFFFFF), (1f - q) * .8f * e)
                }
                liquid(0f, 0f, 0f, 15f, 18.5f, 22f, 16f)
            })
        }
        Art.DATE -> scene(-8f + 10f * sway, pitch = 34f, k = 1.45f, oy = 80f).run {
            plate()
            shadow(0f, 0f, 18f, 18f, .55f)
            cyl(0f, 0f, 0f, 15f, 22f, Mat.WHITE)
            cyl(0f, 22f, 0f, 15.4f, 3f, Mat.DARK)
            // The dial turns so the month two ahead lands on the amber pointer at the front.
            val months = listOf("GEN", "FEB", "MAR", "APR", "MAG", "GIU", "LUG", "AGO", "SET", "OTT", "NOV", "DIC")
            val now = due.minusMonths(2).monthValue - 1
            val target = due.monthValue - 1
            val q = ((t - .15f) / .45f).coerceIn(0f, 1f)
            val rot = 60f * (q * q * (3 - 2 * q))
            months.forEachIndexed { i, mo ->
                var a = ((i - now) * 30f - rot) % 360f
                if (a > 180f) a -= 360f
                if (a < -180f) a += 360f
                val on = i == target && abs(a) < 8f
                val r = 11.4f
                label(mo, sin(rad(a)) * r, 25.1f, cos(rad(a)) * r, if (on) 11f else 8f, if (on) c.acc else hex(0xFFA9AEB4, if (abs(a) > 100f) .55f else 1f), bold = on)
            }
            box(0f, 25.4f, 15.6f, 2.4f, .8f, 2.6f, Mat.AMBER)
            val rr = rad(rot)
            line3(listOf(floatArrayOf(0f, 25.1f, 0f), floatArrayOf(-sin(rr) * 6f, 25.1f, cos(rr) * 6f)), c.acc, 1.6f)
            ball(0f, 25.2f, 0f, .8f, c.acc)
            label(due.format(DateTimeFormatter.ofPattern("d MMM", Locale.ITALY)), 0f, 11f, 15.2f, 11f, if (q >= 1f) hex(0xFFC27A2C) else hex(0xFF6C7278))
        }
        Art.TANK -> scene(-26f + 16f * sway, k = 1.42f, oy = 86f).run {
            plate()
            shadow(0f, 0f, 18f, 13f, .5f)
            val q = (t / .7f).coerceIn(0f, 1f)
            val level = 3f + (1f - (1f - q) * (1f - q)) * 33f
            box(0f, 21f, 0f, 26f, 42f, 17f, Mat.GLASS, inside = {
                box(0f, level / 2f + .4f, 0f, 25f, level, 16f, Mat.WATER)
                val o = p(0f, level, 0f)
                val sh = (sin(t * 40f) + 1) / 2
                d.drawLine(hex(0xFFFFFFFF, .25f + .2f * sh), Offset(o.x - 9f, o.y + 1f), Offset(o.x + 5f, o.y - 1f), .8f * dp1)
            })
            // MAX line round the front and the visible side.
            line3(listOf(floatArrayOf(-13f, 36f, 8.6f), floatArrayOf(13f, 36f, 8.6f)), c.acc, 1.3f, dash = true)
            if (facing(1f, 0f, 0f)) line3(listOf(floatArrayOf(13.1f, 36f, 8.6f), floatArrayOf(13.1f, 36f, -8.6f)), c.acc, 1.3f, dash = true)
            if (facing(-1f, 0f, 0f)) line3(listOf(floatArrayOf(-13.1f, 36f, 8.6f), floatArrayOf(-13.1f, 36f, -8.6f)), c.acc, 1.3f, dash = true)
            label("MAX", -19f, 36f, 8.6f, 9f, c.acc)
            box(0f, 42.8f, 0f, 27.4f, 1.6f, 18.4f, Mat.DARK)
            box(0f, 44.3f, 0f, 10f, 1.4f, 3f, Mat.DARK)
            // Cold water: condensation on the glass.
            for (i in 0..11) {
                val dx = ((i * 37) % 22) - 11f
                val dy = 6f + ((i * 53) % 26)
                if (dy < level) ball(dx, dy, 8.7f, .35f + (i % 3) * .12f, hex(0xFFFFFFFF), .5f)
            }
        }
        Art.BEANS -> scene(-20f + 16f * sway, k = 1.36f, oy = 86f).run {
            plate()
            shadow(0f, 0f, 16f, 16f, .55f)
            cyl(0f, 0f, 0f, 11f, 6f, Mat.DARK)
            cyl(0f, 6f, 0f, 12f, 1.2f, Mat.STEEL, spin = 30f)
            val f = 3f + t * 13f
            val hw = 19f
            box(0f, 21.2f, 0f, hw, 28f, hw, Mat.GLASS, top = 1.35f, inside = {
                val wt = 1f + .35f * f / 28f
                box(0f, 7.2f + f / 2f, 0f, hw - .6f, f, hw - .6f, Mat.BEAN, top = wt)
                // Beans on the surface of the pile.
                val half = (hw * (1f + .35f * f / 28f)) / 2f - 1.8f
                for (i in 0 until 16) {
                    val bx = (((i * 47) % 100) / 100f * 2 - 1) * half
                    val bz = (((i * 71) % 100) / 100f * 2 - 1) * half
                    bean(bx, 7.2f + f + .3f, bz, 1.3f, i * 37f)
                }
                box(0f, 8.6f, 0f, 9f, 1.2f, 1.6f, Mat.AMBER, a = .9f)
                // Falling beans
                for (i in 0..6) {
                    val q = (t * 2.2f + i / 7f) % 1f
                    val top = 7.2f + f
                    bean(-5f + (i * 3.7f) % 10f, 46f - q * (46f - top), -3f + (i * 2.9f) % 6f, 1.5f, i * 50f + q * 320f, 1f - ((q - .9f) * 10f).coerceIn(0f, 1f))
                }
            })
            // The lid, lifted and hovering.
            val ly = 43f + 6f * e + .8f * sin(t * 2 * PI.toFloat())
            shadow(0f, 0f, 14f, 14f, .15f, y = 35.5f)
            box(0f, ly, 0f, 27f, 1.8f, 27f, Mat.DARK)
            cyl(0f, ly + .9f, 0f, 2.4f, 1.2f, Mat.STEEL)
        }
        Art.LOCK -> scene(-22f + 10f * sway, pitch = 30f, k = 1.4f, oy = 100f).run {
            // The machine's front behind, the group head under it.
            shadow(0f, 13f, 30f, 18f, .4f)
            box(0f, 34f, -20f, 46f, 42f, 8f, Mat.STEEL)
            box(0f, 48.5f, -9f, 24f, 7f, 14f, Mat.STEEL)
            cyl(0f, 37.5f, 0f, 10f, 9f, Mat.STEEL)
            cyl(0f, 37f, 0f, 10.4f, 1.2f, Mat.DARK, cap = null)
            val startA = -50f
            val endA = 0f
            val dotOff = -30f
            val ga = rad(startA + dotOff)
            ball(sin(ga) * 10.3f, 42f, cos(ga) * 10.3f, 1f, OrangeDot)
            val la = rad(endA + dotOff)
            val lk = p(sin(la) * 10.6f, 42f, cos(la) * 10.6f)
            val lockOn = t > .72f
            val lc = if (lockOn) c.acc else hex(0xFF2B3035)
            if (lockOn) glow(sin(la) * 10.6f, 42f, cos(la) * 10.6f, 5f, c.acc, .5f)
            d.drawArc(lc, 180f, 180f, false, Offset(lk.x - 2.2f, lk.y - 4.4f), Size(4.4f, 5f), style = Stroke(1.2f * dp1))
            d.drawRoundRect(lc, Offset(lk.x - 3f, lk.y - 1.8f), Size(6f, 4.6f), androidx.compose.ui.geometry.CornerRadius(.8f))
            // The portafilter comes up, then turns from the dot to the lock.
            val y0 = 30f - 14f * (1f - e)
            val q = ((t - .3f) / .4f).coerceIn(0f, 1f)
            val a = startA + (endA - startA) * (q * q * (3 - 2 * q))
            cyl(0f, y0 - 5f, 0f, 3.2f, 5f, Mat.DARK)
            cyl(0f, y0, 0f, 9f, 6.4f, Mat.STEEL, r1 = 10.6f, cap = null, spin = a)
            val pa = rad(a + dotOff)
            ball(sin(pa) * 10.8f, y0 + 4.2f, cos(pa) * 10.8f, 1f, OrangeDot)
            if (q in .02f..0.98f) arc3(0f, y0 + 4.2f, 0f, 14.5f, startA + dotOff, a + dotOff, c.acc, 1.8f)
            val ar = rad(a)
            box(sin(ar) * 12.8f, y0 + 3.6f, cos(ar) * 12.8f, 4.2f, 3.8f, 5f, Mat.STEEL, ry = a)
            box(sin(ar) * 25.5f, y0 + 3.4f, cos(ar) * 25.5f, 4.4f, 3.8f, 21f, Mat.DARK, ry = a)
            cyl(sin(ar) * 36f, y0 + 1.5f, cos(ar) * 36f, 2.2f, 3.8f, Mat.DARK)
        }
        Art.FLUSH -> scene(-16f + 12f * sway, pitch = 22f, k = 1.22f, oy = 90f).run {
            // Machine front, drip tray, group head.
            box(0f, 40f, -20f, 64f, 84f, 8f, Mat.STEEL)
            box(0f, -2f, 2f, 44f, 4f, 30f, Mat.STEEL, topMat = Mat.DARK)
            box(0f, 54f, -9f, 24f, 6f, 14f, Mat.STEEL)
            box(0f, 66f, -15.6f, 34f, 9f, .8f, Mat.DARK)
            label("CLASSIC · M+", 0f, 66f, -15f, 10f, c.acc, glowCol = c.acc)
            cyl(0f, 44f, 0f, 9.5f, 7f, Mat.STEEL)
            cyl(0f, 37.5f, 0f, 9f, 6.5f, Mat.STEEL, r1 = 10f)
            cyl(0f, 33.5f, 0f, 3f, 4f, Mat.DARK)
            val ha = 34f
            val ar = rad(ha)
            box(sin(ar) * 12f, 41f, cos(ar) * 12f, 3.8f, 3.4f, 4.2f, Mat.STEEL, ry = ha)
            box(sin(ar) * 24f, 40.8f, cos(ar) * 24f, 3.8f, 3.2f, 19f, Mat.DARK, ry = ha)
            // Mug fills to the 415 ml line.
            val q = ((t - .12f) / .7f).coerceIn(0f, 1f)
            val level = 1f + q * 18f
            val pouring = t in .1f..0.84f
            shadow(0f, 2f, 15f, 15f, .5f)
            cyl(0f, 0f, 2f, 11.5f, 24f, Mat.GLASS, r1 = 12.5f, open = true, inside = {
                if (pouring) {
                    cyl(-1.3f, level, 2f, .45f, 33.5f - level, Mat.WATER, cap = null)
                    cyl(1.3f, level, 2f, .45f, 33.5f - level, Mat.WATER, cap = null)
                }
                liquid(0f, 0f, 2f, 11.5f, 12.5f, 24f, level)
                arc3(0f, 19f, 2f, 12.3f, -90f, 90f, c.acc, 1.2f, dash = true)
            })
            // Handle
            val hp = listOf(floatArrayOf(12.3f, 19f, 2f), floatArrayOf(18f, 18f, 2f), floatArrayOf(19.6f, 12f, 2f), floatArrayOf(18f, 6f, 2f), floatArrayOf(12f, 5f, 2f))
            line3(hp, if (c.isLight) hex(0xFF283440, .35f) else hex(0xFFFFFFFF, .45f), 2.6f)
            label("415 ml", 23f, 23f, 2f, 9f, c.acc)
            // The beeps, by the display.
            val o = p(17f, 66f, -15f)
            if (t in .08f..0.18f || t in .84f..0.94f) {
                val bq = if (t < .5f) (t - .08f) / .1f else (t - .84f) / .1f
                for (i in 0..1) d.drawArc(c.acc.copy(alpha = 1f - bq), -40f, 80f, false, Offset(o.x + 4f - (i + 1) * 3f, o.y - (i + 1) * 3f), Size((i + 1) * 6f + 2f, (i + 1) * 6f), style = Stroke(1.2f * dp1))
            }
        }
        Art.READY -> scene(-10f + 16f * sway, pitch = 28f, k = 1.45f, oy = 72f).run {
            plate()
            shadow(0f, 0f, 22f, 22f, .5f)
            cyl(0f, 0f, 0f, 17f, 1.8f, Mat.WHITE, r1 = 20f)
            shadow(0f, 0f, 11f, 11f, .35f, y = 1.8f)
            cyl(0f, 1.8f, 0f, 7f, 12f, Mat.WHITE, r1 = 10.5f, open = true, inside = {
                val top = p(0f, 12.6f, 0f)
                val r = 9.6f
                d.withTransform({ scale(1f, ps, top) }) {
                    drawCircle(Brush.radialGradient(listOf(hex(0xFFE0A866), hex(0xFFB8773E), hex(0xFF5A3517)), Offset(top.x - 2f, top.y - 2f), r * 1.1f), r, top)
                    rotate(t * 360f * .15f, top) {
                        drawArc(hex(0xFFF3D2A0, .55f), 20f, 220f, false, Offset(top.x - 5f, top.y - 5f), Size(10f, 10f), style = Stroke(1.4f * dp1, cap = StrokeCap.Round))
                    }
                }
            })
            line3(listOf(floatArrayOf(10.3f, 12f, 0f), floatArrayOf(15f, 11f, 0f), floatArrayOf(15.6f, 7f, 0f), floatArrayOf(11f, 4.5f, 0f)), hex(0xFFE9EBED), 2.4f)
            steam(0f, 14f, 0f, t, e)
        }
    }
}

internal val StripPurple = Color(0xFF9A63D6)
