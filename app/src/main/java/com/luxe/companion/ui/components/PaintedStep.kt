package com.luxe.companion.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.res.ResourcesCompat
import com.luxe.companion.R
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

/** The colours of the painted room, dark and light: look.css names them --pw-…. */
private fun roomColour(name: String, dark: Boolean): Int = when (name) {
    "room" -> if (dark) 0xFF1B1F22 else 0xFFE9ECEE
    "counter" -> if (dark) 0xFF24292D else 0xFFF8F9FA
    "edge" -> if (dark) 0x33FFFFFF else 0x2E14181C
    "line" -> if (dark) 0xBFEBF2F6 else 0xBF46545E
    else -> error("colour $name")
}.toInt()

private val Push = CubicBezierEasing(.4f, 0f, .2f, 1f)

/** Where a moving part is [t] seconds in: shift, width (around x = 250), height (around y = 246) and how solid it is. The same keyframes as in look.css. */
private class Pose(val dx: Float = 0f, val dy: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val alpha: Float = 1f)

/** From 0 to 1 between [a] and [b] of a round of [s] seconds. */
private fun round(t: Float, s: Float, a: Float, b: Float, ease: Easing = Out): Float = ease.transform((((t % s) / s - a) / (b - a)).coerceIn(0f, 1f))

private fun pose(move: String, t: Float, dy: Float): Pose = when (move) {
    "pw-drop" -> Pose(dy = -110 * (1 - round(t, 3.2f, 0f, .42f)), alpha = round(t, 3.2f, 0f, .12f))
    "pw-fit" -> Pose(dy = if (t % 4f < .32f) -104 + 12 * round(t, 4f, 0f, .08f) else -92 * (1 - round(t, 4f, .42f, .68f)), alpha = round(t, 4f, 0f, .08f))
    "pw-heap" -> Pose(sy = if (t % 2.6f / 2.6f < .99f) 1 - .84f * round(t, 2.6f, .28f, .55f, Push) else 1f)
    "pw-press" -> (t % 2.6f / 2.6f).let { k -> Pose(dy = if (k < .8f) -60 + 62 * round(t, 2.6f, .1f, .55f, Push) else 2 - 62 * round(t, 2.6f, .8f, 1f, Push)) }
    "pw-lift" -> round(t, 3f, .15f, .6f).let { Pose(dy = -104 * it, alpha = 1 - it) }
    "pw-in" -> Pose(alpha = Out.transform((t / .5f).coerceAtMost(1f)))
    "pw-slide" -> Pose(dx = -120 * (1 - Out.transform((t / 1.1f).coerceAtMost(1f))))
    "pw-set" -> Pose(dy = 96 * (1 - round(t, 3.4f, 0f, .5f)), alpha = round(t, 3.4f, 0f, .14f))
    "pw-low" -> Pose(dy = 44f)
    "pw-seat" -> Pose(dy = 44 * (1 - round(t, 3.4f, 0f, .22f)))
    "ring" -> (t / 1.1f % 2f).let { Pose(alpha = .45f + .55f * androidx.compose.animation.core.FastOutSlowInEasing.transform(if (it < 1) it else 2 - it)) }
    "up" -> Pose(dy = dy)
    else -> if (move.startsWith(TURN)) Pose(alpha = if (move.drop(TURN.length).toInt() == ((t % 3.4f / 3.4f - .24f) / .42f * TURNS).toInt().coerceIn(0, TURNS - 1)) 1f else 0f) else Pose()
}

/** The handle turning towards you is [TURNS] frames, one shown at a time (Turning in painted.tsx). */
private const val TURN = "pw-turn"
private const val TURNS = 30

/** Moving parts seen standing still when animations are off, and in screenshots. */
private fun settled(move: String, dy: Float): Pose = when (move) { "pw-low", "up" -> pose(move, 0f, dy); "pw-fit" -> Pose(dy = -92f); else -> Pose(alpha = if (move.startsWith(TURN) && move != "$TURN${TURNS - 1}") 0f else 1f) }

/**
 * One painted picture of the guide, read from assets/painted.json. The drawings live in web/src/screens/painted.tsx and
 * `npm run companion` writes them out as plain shapes: change them there, never in the file.
 */
internal class Painting(private val low: RectF, private val wide: RectF, private val parts: List<Part>) {
    sealed interface Part
    class Shape(val path: Path?, val fill: Paint?, val line: Paint?, val text: String? = null, val x: Float = 0f, val y: Float = 0f) : Part
    class Lcd(val x: Float, val y: Float, val k: Float, val mine: Boolean, val alpha: Float) : Part
    class Moving(val move: String, val dy: Float, val clip: Path?, val parts: List<Part>) : Part

    /** What stands still from the back on up is painted into one bitmap; the rest every frame. */
    private val still = parts.indexOfFirst { it is Moving && (it.clip == null) }.let { if (it < 0) parts.size else it }
    val moves = still < parts.size

    private fun Canvas.place(w: Float, h: Float, upright: Boolean) {
        val v = if (upright) low else wide
        val s = max(w / v.width(), h / v.height())
        translate(w / 2, h / 2)
        scale(s, s)
        translate(-v.centerX(), -v.centerY())
    }

    fun drawStill(c: Canvas, w: Float, h: Float, upright: Boolean, mine: Int, rec: Int?) = part(c, w, h, upright) { parts.subList(0, still).forEach { draw(c, it, null, mine, rec, 1f) } }

    fun drawMoving(c: Canvas, w: Float, h: Float, upright: Boolean, t: Float?) = part(c, w, h, upright) { parts.subList(still, parts.size).forEach { draw(c, it, t, 0, null, 1f) } }

    private inline fun part(c: Canvas, w: Float, h: Float, upright: Boolean, body: () -> Unit) { c.save(); c.place(w, h, upright); body(); c.restore() }

    /** [a]: how solid the group it moves with is. Each shape fades by itself: a layer over the whole screen is slow on the dock. */
    private fun draw(c: Canvas, p: Part, t: Float?, mine: Int, rec: Int?, a: Float) {
        when (p) {
            is Shape -> if (p.text != null) c.drawText(p.text, p.x, p.y, p.fill!!) else { p.fill?.let { c.fade(p.path!!, it, a) }; p.line?.let { c.fade(p.path!!, it, a) } }
            is Lcd -> digits(c, p, if (p.mine) mine else rec)
            is Moving -> {
                val at = if (t == null) settled(p.move, p.dy) else pose(p.move, t, p.dy)
                if (at.alpha * a <= 0f) return
                c.save()
                c.translate(at.dx, at.dy)
                if (at.sx != 1f || at.sy != 1f) c.scale(at.sx, at.sy, 250f, 246f)
                p.clip?.let { c.clipPath(it) }
                p.parts.forEach { draw(c, it, t, mine, rec, a * at.alpha) }
                c.restore()
            }
        }
    }

    private fun Canvas.fade(path: Path, paint: Paint, a: Float) {
        val own = paint.alpha
        if (a < 1f) paint.alpha = (own * a).roundToInt()
        drawPath(path, paint)
        paint.alpha = own
    }

    private fun digits(c: Canvas, l: Lcd, n: Int?) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        (n?.toString()?.padStart(2, '0') ?: "--").forEachIndexed { k, d ->
            c.save()
            c.translate(l.x, l.y)
            c.scale(l.k, l.k)
            c.translate(k * 29f, 0f)
            SEGMENTS.forEachIndexed { i, s ->
                val on = if (d == '-') i == 6 else LIT[d - '0'][i] == '1'
                paint.color = 0xF4F7F8 or ((l.alpha * (if (on) 255 else 18)).roundToInt() shl 24)
                c.drawPath(s, paint)
            }
            c.restore()
        }
    }

    companion object {
        private val SEGMENTS = listOf("M3 0h14l-3 4H6z", "M20 3v15l-4-3V7z", "M20 22v15l-4-4v-8z", "M3 40h14l-3-4H6z", "M0 22v15l4-4v-8z", "M0 3v15l4-3V7z", "M3 20l3-2h8l3 2-3 2H6z")
            .map { PathParser().parsePathString(it).toPath().asAndroidPath() }
        private val LIT = listOf("1111110", "0110000", "1101101", "1111001", "0110011", "1011011", "1011111", "1110000", "1111111", "1111011")

        private val files = java.util.concurrent.ConcurrentHashMap<String, JSONObject>()

        fun load(ctx: Context, name: String, dark: Boolean, file: String = "painted.json"): Painting {
            val all = files[file] ?: JSONObject(ctx.assets.open(file).use { it.readBytes().decodeToString() }).also { files[file] = it }
            val face = runCatching { ResourcesCompat.getFont(ctx, R.font.dm_sans) }.getOrNull() ?: Typeface.SANS_SERIF
            val p = all.getJSONObject("pics").getJSONObject(name)
            return Painting(box(p.getJSONArray("low")), box(p.getJSONArray("wide")), Reader(all.getJSONObject("grads"), dark, face).parts(p.getJSONArray("k")))
        }

        private fun box(a: JSONArray) = RectF(a.f(0), a.f(1), a.f(0) + a.f(2), a.f(1) + a.f(3))
        private fun JSONArray.f(i: Int) = getDouble(i).toFloat()
        private fun JSONObject.f(k: String, or: Float) = optDouble(k, or.toDouble()).toFloat()
    }

    private class Reader(val grads: JSONObject, val dark: Boolean, val face: Typeface) {
        fun parts(a: JSONArray): List<Part> = (0 until a.length()).map { part(a.getJSONObject(it)) }

        private fun part(o: JSONObject): Part {
            val alpha = o.f("a", 1f)
            val b = o.optJSONArray("b")
            return when (o.getString("t")) {
                "g" -> Moving(o.optString("c"), o.f("dy", 0f), o.optJSONArray("clip")?.let(::rect), parts(o.getJSONArray("k")))
                "lcd" -> Lcd(o.f("x", 0f), o.f("y", 0f), o.f("k", 1f), o.getString("n") == "mine", alpha)
                "t" -> Shape(null, paint(colour(o.getString("f")), alpha).apply {
                    textSize = b!!.f(2)
                    typeface = face
                    isFakeBoldText = false
                    if (o.getInt("w") > 400) fontVariationSettings = "'wght' ${o.getInt("w")}"
                    textAlign = when (o.getInt("at")) { 1 -> Paint.Align.CENTER; 2 -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
                }, null, o.getString("s"), b!!.f(0), b.f(1))
                else -> {
                    val path = when (o.getString("t")) {
                        "r" -> rect(b!!)
                        "o" -> Path().apply { addOval(RectF(b!!.f(0) - b.f(2), b.f(1) - b.f(3), b.f(0) + b.f(2), b.f(1) + b.f(3)), Path.Direction.CW) }
                        else -> PathParser().parsePathString(o.getString("d")).toPath().asAndroidPath()
                    }
                    val fill = o.optString("f").takeIf { it.isNotEmpty() }?.let { f ->
                        if (f[0] == '@') paint(-0x1000000, alpha).apply { shader = shade(f.drop(1), path) } else paint(colour(f), alpha)
                    }
                    val line = o.optString("l").takeIf { it.isNotEmpty() }?.let { l ->
                        paint(colour(l), alpha).apply { style = Paint.Style.STROKE; strokeWidth = o.f("lw", 1f); if (o.has("cap")) { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND } }
                    }
                    Shape(path, fill, line)
                }
            }
        }

        private fun rect(b: JSONArray) = Path().apply { addRoundRect(RectF(b.f(0), b.f(1), b.f(0) + b.f(2), b.f(1) + b.f(3)), b.f(4), b.f(4), Path.Direction.CW) }

        private fun colour(s: String): Int = if (s[0] == '#') s.drop(1).toLong(16).toInt() else roomColour(s, dark)

        private fun paint(argb: Int, alpha: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb; this.alpha = (color ushr 24).times(alpha).roundToInt() }

        /** A gradient over the shape's own box, as SVG has it. */
        private fun shade(name: String, path: Path): Shader {
            val g = grads.getJSONObject(name)
            val s = g.getJSONArray("s")
            val at = FloatArray(s.length()) { s.getJSONArray(it).f(0) }
            val colours = IntArray(s.length()) { colour(s.getJSONArray(it).getString(1)) }
            val b = RectF().also { path.computeBounds(it, true) }
            if (g.getInt("r") == 1) return RadialGradient(0f, 0f, 1f, colours, at, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(b.width() / 2, b.height() / 2); postTranslate(b.centerX(), b.centerY()) })
            }
            return if (g.getInt("down") == 1) LinearGradient(0f, b.top, 0f, b.bottom, colours, at, Shader.TileMode.CLAMP) else LinearGradient(b.left, 0f, b.right, 0f, colours, at, Shader.TileMode.CLAMP)
        }
    }
}

/** The painted pictures by name, and how many sentences have one of their own. */
internal val PAINTED = mapOf("wheel" to 1, "panel" to 1, "select" to 2, "froth" to 1, "frothgo" to 1, "size" to 1, "dots" to 1, "start" to 1, "basket" to 3, "basketsingle" to 1, "basketluxe" to 1, "tamp" to 3, "lock" to 2, "jug" to 1)

/**
 * What to touch, painted with the light and metal of the brew scene. [art] follows the lit sentence ([beat]); [mine] and [rec]
 * stand in the machine's window. The web's twin is PaintedStep in web/src/screens/painted.tsx.
 */
@Composable
fun PaintedStep(art: String, beat: Int, mine: Int, rec: Int?, modifier: Modifier = Modifier, basket: Basket? = null) {
    val ctx = LocalContext.current
    val upright = LocalPortrait.current
    val dark = !LocalLuxe.current.isLight
    val density = LocalDensity.current.density
    val calm = rememberCalm() || ClipView.ON_JVM
    val awake = LocalAwake.current
    BoxWithConstraints(modifier.clipToBounds().background(androidx.compose.ui.graphics.Color(roomColour("room", dark)))) {
        val w = (maxWidth.value * density).roundToInt()
        val h = (maxHeight.value * density).roundToInt()
        // The basket to fit is drawn in its own size; once in, all three look the same.
        val own = if (art == "basket" && beat == 0) when (basket) { Basket.SINGLE -> "single"; Basket.LUXE -> "luxe"; else -> "" } else ""
        // The same picture as the lock step's second sentence.
        val name = if (art == "turn") "lock1" else art + own + beat.coerceAtMost((PAINTED[art] ?: 1) - 1)
        val ready by produceState<Pair<Painting, android.graphics.Bitmap>?>(null, name, w, h, dark, mine, rec) {
            value = withContext(Dispatchers.Default) {
                val p = Painting.load(ctx, name, dark)
                p to android.graphics.Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
                    .also { p.drawStill(Canvas(it), w.toFloat(), h.toFloat(), upright, mine, rec) }
            }
        }
        var t by remember(name) { mutableFloatStateOf(0f) }
        LaunchedEffect(name, ready != null, awake) {
            if (calm || !awake || ready?.first?.moves != true) return@LaunchedEffect
            val from = withFrameNanos { it }
            while (true) withFrameNanos { t = (it - from) / 1e9f }
        }
        val shown by animateFloatAsState(if (ready != null) 1f else 0f, tween(220), label = "painted")
        Spacer(Modifier.fillMaxSize().graphicsLayer { alpha = shown }.drawBehind {
            val (p, back) = ready ?: return@drawBehind
            val c = drawContext.canvas.nativeCanvas
            c.drawBitmap(back, 0f, 0f, null)
            p.drawMoving(c, size.width, size.height, upright, if (calm) null else t)
        })
    }
}
