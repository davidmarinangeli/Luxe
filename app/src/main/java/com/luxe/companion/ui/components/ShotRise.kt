package com.luxe.companion.ui.components

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What the coffee on the screen follows: the seconds of the extraction, the window they should end in, whether it pours, and whether the shot still runs. */
class RiseNow(val main: Double?, val band: ClosedFloatingPointRange<Double>?, val flow: Boolean, val live: Boolean = true)

/** Where [s] seconds stand from the bottom of the screen, 0 to 1: the window ends at three quarters. */
internal fun riseAt(s: Double, band: ClosedFloatingPointRange<Double>?): Float = (s / ((band?.endInclusive ?: 30.0) * 1.34)).toFloat().coerceIn(0f, .97f)

/**
 * The shot, filling the screen: coffee rises with the seconds and its crema should stop inside the amber window. Made to be
 * read from across the kitchen. The web draws the same in web/src/shotrise.ts: change both. [mark] writes a window's edge.
 */
@Composable
fun ShotRise(now: RiseNow, modifier: Modifier = Modifier, mark: (Double) -> String) {
    val latest by rememberUpdatedState(now)
    val calm = rememberCalm()
    val awake = LocalAwake.current
    val density = LocalDensity.current.density
    BoxWithConstraints(modifier.background(Tone.dark.ground).clipToBounds()) {
        val w = maxWidth.value
        val high = maxHeight
        val rise = remember(w, high) { Rise(w, high.value) }
        var frame by remember { mutableLongStateOf(0L) }
        LaunchedEffect(rise, awake) {
            if (calm || !awake || ClipView.ON_JVM) return@LaunchedEffect
            var last = withFrameNanos { it }
            while (true) withFrameNanos { t -> rise.step(((t - last) / 1e9f).coerceIn(0f, .05f), latest); last = t; frame = t }
        }
        if (calm || ClipView.ON_JVM) LaunchedEffect(rise, now.main, now.flow) { repeat(if (calm) 1 else 60) { rise.step(.05f, latest, still = calm) }; frame++ }
        Spacer(Modifier.fillMaxSize().drawBehind { frame; drawContext.canvas.nativeCanvas.let { it.save(); it.scale(density, density); rise.draw(it, latest.band); it.restore() } })
        now.band?.let { b ->
            for ((s, below) in listOfNotNull(b.endInclusive to false, (b.start to true).takeIf { now.live })) Box(Modifier.align(Alignment.TopEnd).padding(end = 16.dp).offset(y = high * (1 - riseAt(s, b)) + if (below) 5.dp else (-25).dp)) {
                H(mark(s), 15.sp, color = Color(0xFFFFD08C), tabular = true, maxLines = 1, shadow = Tone.dark.shade)
            }
        }
    }
}

private class Rise(private val w: Float, private val h: Float) {
    private var t = 0f
    private var level = -1f
    private var flow = 0f
    private var head = 0f
    private var glow = 0f

    /** Where the coffee falls, clear of the words at the left. */
    private val px = w * if (w > h) .7f else .78f
    private val gap = min(24f, w * .05f)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = argb(.75f, 0xFFE2B4) }
    private val path = Path()
    private val box = RectF()
    private val cloud = RadialGradient(0f, 0f, 1f, argb(1f, 0xCE8C48), argb(0f, 0xCE8C48), Shader.TileMode.CLAMP)
    private val cool = RadialGradient(px, h * .35f, max(w, h) * .8f, argb(.75f, 0x3A3C3E), argb(0f, 0x0F1012), Shader.TileMode.CLAMP)
    private val warm = RadialGradient(px, h * .35f, max(w, h) * .8f, argb(.75f, 0x865624), argb(0f, 0x0F1012), Shader.TileMode.CLAMP)
    private val ropes = listOf(-1f, 1f).map { q ->
        (px + q * gap).let { x -> LinearGradient(x - 5, 0f, x + 5, 0f, intArrayOf(argb(1f, 0x4A210B), argb(1f, 0xA65F25), argb(1f, 0xE0A45C), argb(1f, 0x99551F), argb(1f, 0x3D1A08)), floatArrayOf(0f, .3f, .52f, .75f, 1f), Shader.TileMode.CLAMP) }
    }

    fun step(dt: Float, n: RiseNow, still: Boolean = false) {
        t += dt
        val want = n.main?.let { riseAt(it, n.band) } ?: 0f
        level = if (level < 0 || still) want else level + (want - level) * min(1f, dt * 7)
        flow = (flow + if (n.flow) dt * 4 else -dt * 3).coerceIn(0f, 1f)
        head = if (n.flow) min(1f, head + dt * 2.6f) else if (flow > 0) head else 0f
        val inside = n.band != null && n.main != null && n.main in n.band
        glow += ((if (inside) 1f else 0f) - glow) * if (still) 1f else min(1f, dt * 4)
    }

    private fun wave(x: Float, sy: Float): Float {
        val d = abs(x - px) / (w * .22f)
        return sy + sin(x * .013f + t * 1.1f) * 2.4f + sin(x * .031f - t * 1.7f) * 1.3f + flow * sin(d * 9 - t * 7) * 3.4f * exp(-d * 1.5f)
    }

    private fun surface(sy: Float, closed: Boolean): Path {
        path.rewind()
        path.moveTo(0f, wave(0f, sy))
        var x = 8f
        while (x <= w + 8) { path.lineTo(x, wave(x, sy)); x += 8 }
        if (closed) { path.lineTo(w + 8, h + 2); path.lineTo(0f, h + 2); path.close() }
        return path
    }

    private fun down(y0: Float, y1: Float, vararg s: Pair<Float, Int>) = LinearGradient(0f, y0, 0f, y1, IntArray(s.size) { s[it].second }, FloatArray(s.size) { s[it].first }, Shader.TileMode.CLAMP)
    private fun Paint.with(s: Shader, a: Float = 1f) = apply { color = argb(a, 0); shader = s }
    private fun Paint.with(c: Int) = apply { shader = null; color = c }

    fun draw(c: Canvas, band: ClosedFloatingPointRange<Double>?) {
        val lv = max(0f, level)
        val sy = h * (1 - lv)
        // The light behind, warmer once the coffee is where it should be.
        c.drawRect(0f, 0f, w, h, fill.with(cool, 1 - glow))
        if (glow > .01f) c.drawRect(0f, 0f, w, h, fill.with(warm, glow))
        if (band != null) c.drawRect(0f, h * (1 - riseAt(band.endInclusive, band)), w, h * (1 - riseAt(band.start, band)), fill.with(argb(.1f + .12f * glow, 0xFFB14A)))
        if (flow > 0) listOf(-1f, 1f).forEachIndexed { n, q ->
            val x = px + q * gap
            val end = head * (sy + 6)
            path.rewind()
            for (i in 0..16) (x + sin(i * .9f - t * 9 + q) * i * .05f - 4 + i * .1f).let { if (i == 0) path.moveTo(it, 0f) else path.lineTo(it, end * i / 16) }
            for (i in 16 downTo 0) path.lineTo(x + sin(i * .9f - t * 9 + q) * i * .05f + 4 - i * .1f, end * i / 16)
            path.close()
            c.drawPath(path, fill.with(ropes[n], min(1f, flow * 1.4f)))
        }
        if (lv > .002f) {
            c.drawPath(surface(sy, true), fill.with(down(sy, h + 1, 0f to argb(1f, 0x7D4119), .3f to argb(1f, 0x43200F), 1f to argb(1f, 0x170904))))
            c.save()
            c.clipPath(path)
            // Coffee tumbling in under the streams.
            if (flow > .05f) for (i in 0 until 26) {
                val k = (t * (.2f + (i % 5) * .04f) + i * .137f) % 1f
                val r = 12f + (i % 4) * 8
                c.save()
                c.translate(px + (if (i % 2 == 1) gap else -gap) + sin(i * 2.4f + t * .4f) * (20 + 70 * k), sy + 16 + k * min(h - sy, h * .5f))
                c.scale(r * 2.4f, r * 2)
                c.drawCircle(0f, 0f, 1f, fill.with(cloud, sin(k * PI.toFloat()) * .5f * (1 - k) * flow))
                c.restore()
            }
            c.drawRect(0f, sy - 10, w, sy + 44, fill.with(down(sy - 6, sy + 40, 0f to argb(1f, 0xE6AE69), .32f to argb(1f, 0xC98743), .6f to argb(.7f, 0x965222), 1f to argb(0f, 0x5A2A0E))))
            fill.with(argb(.34f, 0xFFE8C4))
            for (i in 0 until 30) {
                val x = i * .618f % 1f * w + sin(t * .3f + i) * 5
                val r = .8f + i * .27f % 1f * 2
                val y = wave(x, sy) + 4 + i * .37f % 1f * 9
                box.set(x - r, y - r, x + r, y + r)
                c.drawOval(box, fill)
            }
            c.restore()
            c.drawPath(surface(sy, false), line)
        }
        if (band != null) for (s in listOf(band.start, band.endInclusive)) (h * (1 - riseAt(s, band))).let { y -> c.drawRect(0f, y - 1, w, y + 1, fill.with(argb(.75f + .25f * glow, 0xFFBE64))) }
    }

    private companion object { fun argb(a: Float, rgb: Int) = ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or rgb }
}
