package com.luxe.companion.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.provider.Settings
import android.util.LruCache
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/*
 * The look (owner, 2026-12-25): the machine's own materials. Satin steel for what you hold on to (menu, buttons, the pages
 * of Beans, Care and Settings), black glass and studio light for what you look at, amber only for "touch this" and
 * "listening". Satin is bead-blasted metal: one soft light from the top left, no gloss band, no engraving, no bevels.
 * The web's twin is look.css; the pictures are the same files (web/public/art).
 */

/** The phone is held upright: screens lie in one column and the menu at the bottom. */
val LocalPortrait = staticCompositionLocalOf { false }

/** What a scrolling page leaves free at its end, so its last line can come up from under the lying menu. */
val LocalMenuPad = staticCompositionLocalOf { 0.dp }

/** The way everything that enters or moves slows down. */
val Out = CubicBezierEasing(.23f, 1f, .32f, 1f)

val Amber = Color(0xFFFFB14A)
val Ground = Color(0xFF0F1012)
val Pressed = Color(0xFF17191B)
internal val SatinInk = Color(0xFF131618)
private val Due = Color(0xFFD9480F)

/** Animations switched off in the phone's settings. */
@Composable
fun rememberCalm(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/* ---------- Pictures ---------- */

/** Our own 3D pictures and clips of the machine (assets/art). A few stay decoded: the guide goes back and forth. */
object Art {
    private val kept = object : LruCache<String, ImageBitmap>(5) {}

    fun load(ctx: Context, name: String): ImageBitmap? = synchronized(kept) {
        kept.get(name) ?: runCatching { ctx.assets.open("art/$name").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()?.also { kept.put(name, it) }
    }
}

@Composable
fun rememberArt(name: String): ImageBitmap? {
    val ctx = LocalContext.current
    return remember(name) { Art.load(ctx, name) }
}

/* ---------- Satin ---------- */

/** One soft light from the top left over the shape; [cx]..[ry] as in the CSS radial-gradient(rx ry at cx cy). */
private fun light(cx: Float, cy: Float, rx: Float, ry: Float, vararg stops: Pair<Float, Color>) = object : ShaderBrush() {
    override fun createShader(size: Size): Shader = RadialGradientShader(
        center = Offset(size.width * cx, size.height * cy), radius = max(size.width * rx, size.height * ry),
        colors = stops.map { it.second }, colorStops = stops.map { it.first },
    )
}

private val SatinSheet = light(.12f, -.4f, 1.3f, 2.6f, 0f to Color(0xFFECEEEF), .62f to Color(0xFFCFD2D4), 1f to Color(0xFFC5C9CB))
internal val SatinButton = light(.18f, -.9f, 1.2f, 3f, 0f to Color.White, .58f to Color(0xFFDFE2E3), 1f to Color(0xFFD2D6D8))
private val SatinPaper = light(.1f, -.1f, 1.2f, .9f, 0f to Color(0xFFF3F4F5), .6f to Color(0xFFDCDFE1), 1f to Color(0xFFD0D4D6))
private val PaleSheet = Brush.verticalGradient(listOf(Color(0xFFFAFBFB), Color(0xFFF1F3F4)))

/** The blasted grain, laid over a satin fill. */
@Composable
private fun rememberGrain(): Brush? {
    val img = rememberArt("blast.png") ?: return null
    return remember(img) { ShaderBrush(ImageShader(img, TileMode.Repeated, TileMode.Repeated)) }
}

internal fun Modifier.satin(fill: Brush, shape: Shape, lift: Dp): Modifier = composed {
    val grain = rememberGrain()
    shadow(lift, shape, clip = false).clip(shape).background(fill).drawBehind { grain?.let { drawRect(it, alpha = .10f) } }
}

/** The page of Beans, Shots, Care, Settings and the coach: the machine's satin body itself. */
fun Modifier.satinPage(): Modifier = composed {
    val grain = rememberGrain()
    background(SatinPaper).drawBehind { grain?.let { drawRect(it, alpha = .10f) } }
}

/** The one thing to press: a satin button. */
@Composable
fun SteelButton(label: String, modifier: Modifier = Modifier, icon: IconSpec? = null, big: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val h = if (big) 58.dp else 52.dp
    Row(
        modifier.press(enabled, onClick).heightIn(min = h).alpha(if (enabled) 1f else .5f).satin(SatinButton, RoundedCornerShape(h / 2), 8.dp)
            .padding(horizontal = if (big) 28.dp else 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) LuxeIcon(icon, 18.dp, SatinInk)
        H(label, if (big) 19.sp else 17.sp, color = SatinInk, maxLines = 1, minSize = 13.sp, letterSpacing = TextUnit.Unspecified)
    }
}

/** A quieter action over the picture: smoked glass. */
@Composable
fun GlassPill(label: String, modifier: Modifier = Modifier, icon: IconSpec? = null, trailing: IconSpec? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val ink = if (enabled) Color.White else Color(0xFFB9BDC1)
    Row(
        modifier.press(enabled, onClick).heightIn(min = 44.dp).clip(shape).background(Color(0xD1181B1E)).border(1.dp, Color.White.copy(alpha = .24f), shape)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) LuxeIcon(icon, 18.dp, ink)
        Txt(markBold(label, ink), size = 15.sp, weight = FontWeight.SemiBold, color = ink, lineHeight = 17.sp, maxLines = 2, minSize = 13.sp)
        if (trailing != null) LuxeIcon(trailing, 15.dp, ink)
    }
}

/** A satin tile with words on it (the three tastes). */
@Composable
fun SatinTile(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) =
    Column(
        modifier.press(onClick = onClick).satin(SatinButton, RoundedCornerShape(16.dp), 6.dp).padding(horizontal = 11.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) { content() }

/* ---------- The menu ---------- */

/** Where a page belongs. The shots live with the beans they were made from. */
enum class Place { DRINKS, BEANS, CARE, SETTINGS }

/** Scrolling down shrinks the lying menu to its signs, up brings the words back. Small wobbles do nothing. */
class MenuShrink : NestedScrollConnection {
    var small by mutableStateOf(false)
    private var run = 0f

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // At the top, or a page that does not scroll: the words.
        if (available.y > 0f) { run = 0f; small = false; return Offset.Zero }
        val d = -consumed.y
        if (d != 0f) run = if (sign(d) == sign(run)) run + d else d
        if (run > 40f) small = true else if (run < -40f) small = false
        return Offset.Zero
    }
}

/**
 * The menu, always there: a satin pill floating over the page, a black-glass window with an amber sign where you are. It
 * stands at the left on the dock (two signs above the notch, two below; the Mi A2 Lite's cutout is at 120..273 of 393 dp)
 * and lies at the bottom of an upright phone. Seven quick taps on its empty middle leave the kiosk ([onSecret]).
 */
@Composable
fun MenuPill(current: Place?, labels: Map<Place, String>, due: Set<Place>, small: Boolean, enabled: Boolean = true, onSecret: () -> Unit = {}, onSelect: (Place) -> Unit) {
    val pale = com.luxe.companion.ui.theme.LocalLuxe.current.isLight
    val fill = if (pale) PaleSheet else SatinSheet
    if (LocalPortrait.current) {
        val w by animateFloatAsState(if (small) 1f else 0f, tween(320, easing = Out), label = "small")
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp), contentAlignment = Alignment.BottomCenter) {
            val full = minOf(maxWidth, 460.dp)
            Row(
                Modifier.width(full + (228.dp - full) * w).height(60.dp - 8.dp * w).satin(fill, RoundedCornerShape(30.dp), 10.dp).padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Place.entries.forEach { p -> PillPlace(p, labels[p].orEmpty(), p == current, p in due, 1f - w, enabled, Modifier.weight(1f).fillMaxHeight()) { onSelect(p) } }
            }
        }
        return
    }
    val secret by rememberUpdatedState(onSecret)
    Column(
        Modifier.width(74.dp).fillMaxHeight().satin(fill, RoundedCornerShape(26.dp), 10.dp).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        @Composable
        fun one(p: Place) = PillPlace(p, labels[p].orEmpty(), p == current, p in due, 1f, enabled, Modifier.fillMaxWidth().height(62.dp)) { onSelect(p) }
        one(Place.DRINKS); one(Place.BEANS)
        Box(
            Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                var taps = 0
                var last = 0L
                detectTapGestures {
                    val now = SystemClock.uptimeMillis()
                    // Each tap must follow the previous one within 1 s.
                    if (now - last > 1000) taps = 0
                    last = now
                    if (++taps >= 7) { taps = 0; secret() }
                }
            },
        )
        one(Place.CARE); one(Place.SETTINGS)
    }
}

@Composable
private fun PillPlace(p: Place, label: String, on: Boolean, due: Boolean, words: Float, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val icon = when (p) { Place.DRINKS -> Icons.Cup; Place.BEANS -> Icons.Bean; Place.CARE -> Icons.Drop; Place.SETTINGS -> Icons.Dial }
    val shape = RoundedCornerShape(if (LocalPortrait.current) 25.dp else 20.dp)
    Column(
        modifier.press(enabled, onClick).clip(shape).background(if (on) Pressed else Color.Transparent).semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            LuxeIcon(icon, 23.dp, if (on) Amber else Color(0xFF1B1F22))
            if (due) Box(Modifier.align(Alignment.TopEnd).absoluteOffset(x = 7.dp, y = (-3).dp).size(10.dp).background(Due, CircleShape))
        }
        if (words > .02f) Txt(
            label, Modifier.padding(top = 2.dp * words, start = 2.dp, end = 2.dp).height(16.dp * words).alpha(((words - .5f) * 2f).coerceIn(0f, 1f)),
            size = 12.5.sp, weight = FontWeight.SemiBold, color = if (on) Color.White else Color(0xFF1B1F22), maxLines = 1, minSize = 9.5.sp, align = TextAlign.Center,
        )
    }
}

/** The shots live with the coffee they were made from: Coffee or Shots, on top of both pages. */
@Composable
fun BeansSeg(shots: Boolean, coffee: String, shotsLabel: String, onCoffee: () -> Unit, onShots: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(26.dp)).background(Color(0x1A14181C)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(Triple(coffee, !shots, onCoffee), Triple(shotsLabel, shots, onShots)).forEach { (label, on, go) ->
            Box(
                Modifier.press { if (!on) go() }.height(42.dp).clip(RoundedCornerShape(21.dp)).background(if (on) Pressed else Color.Transparent).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { H(label, 15.5.sp, color = if (on) Color.White else Color(0xFF2F363B), maxLines = 1) }
        }
    }
}

/* ---------- The machine and the drink on its shelf ---------- */

/** Drinks nothing brown runs into: froth, water and the ones made of matcha, cocoa or tea. */
private fun noCoffee(d: Drink) = d.kind == DrinkKind.FROTH || d.id == "hot_water" || Regex("matcha_(cloud|hot|iced)|cocoa|london").containsMatchIn(d.id) ||
    (d.mine != null && d.mine.base == null)

/** The picture's place in its window: on the dock pushed to the right, on an upright phone slid up by [up] of its width. */
@Composable
private fun Framed(name: String, up: Float, modifier: Modifier, content: @Composable BoxScope.(w: Dp, h: Dp) -> Unit) {
    val portrait = LocalPortrait.current
    BoxWithConstraints(modifier.clipToBounds().background(Ground)) {
        val h = if (portrait) maxWidth * 16f / 9f else max(maxHeight.value, (maxWidth.value + 86f) * .474f).dp
        val w = if (portrait) maxWidth else h * 829f / 393f
        val x = if (portrait) 0.dp else maxWidth - w + maxWidth * .13f
        val y = if (portrait) -maxWidth * up else maxHeight - h
        Box(Modifier.absoluteOffset(x, y).requiredSizeTopLeft(w, h)) {
            rememberArt("${name}_${if (portrait) "p" else "l"}.jpg")?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            // Upright the window may be taller than the picture: it runs out into the ground instead of ending on a line.
            if (portrait) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.8f to Color.Transparent, .98f to Ground)))
            content(w, h)
        }
    }
}

/** Its own size and its corner where it was put, also where that runs over the edges of the window. */
private fun Modifier.requiredSizeTopLeft(w: Dp, h: Dp): Modifier = wrapContentSize(Alignment.TopStart, unbounded = true).size(w, h)

/**
 * The machine's brew group with the drink standing on its shelf: the picture is the 3D machine, the drink is drawn from its
 * layers, so any recipe (custom ones too) stands in the same light. [fills] null: the finished drink, with one short pour.
 */
@Composable
fun Stage(d: Drink, modifier: Modifier = Modifier, fills: List<Float>? = null, glowAt: Int = -1, stream: Boolean = fills == null, up: Float = .62f) {
    val portrait = LocalPortrait.current
    Framed("stage", up, modifier) { w, h ->
        val spec = remember(d.id, d.mine) { glassOf(d) }
        // As tall as the drink is on the shelf.
        val at = if (portrait) Spouts.Upright else Spouts.Dock
        val k = at.scale * (w.value / at.w)
        val sx = w * (at.cx / at.w)
        val sy = h * (at.floor / at.h)
        if (stream && !noCoffee(d)) Streams(spec, at, brief = fills == null)
        val gw = (spec.outerW * k).dp
        val gh = (spec.h * k).dp
        // The handle hangs out on the right: the cup itself stays under the spouts.
        Box(Modifier.absoluteOffset(sx - (spec.w * k / 2f).dp, sy - gh).requiredSizeTopLeft(gw, gh)) {
            if (fills == null) DrinkGlass(spec, k, glow = false) else StagedGlass(spec, k, fills, glowAt, floor = false, falling = false)
        }
    }
}

/**
 * Where the coffee leaves the portafilter in one of our pictures of the machine, and the middle of the shelf under it, in dp on the
 * size the picture is drawn for ([w] x [h]); [scale] is the glass's scale there. Mirrored by web `spouts.ts`.
 */
class Spouts(val w: Float, val h: Float, val left: Float, val right: Float, val y: Float, val cx: Float, val floor: Float, val scale: Float) {
    class Fall(val x: Float, val y: Float, val bend: Float, val inX: Float, val end: Float)

    /** A stream from the spout opening at [x]: it falls in one soft curve, leaning in where the glass is narrower than the spouts are apart. */
    fun fall(spec: GlassSpec, x: Float): Fall {
        val off = min(abs(x - cx) / scale, spec.inside(spec.h * LAND) - FREE)
        val end = floor - spec.h * LAND * scale
        return Fall(x, y, y + (end - y) * BEND, cx + sign(x - cx) * off * scale, end)
    }

    companion object {
        /** The streams land this high above the floor (a share of the glass), this far from the wall (its own units). */
        private const val LAND = .08f
        private const val FREE = 3f
        /** How far down the stream still hangs straight under the spout. */
        private const val BEND = .15f
        val Dock = Spouts(829f, 393f, 829 * .6237f, 829 * .7195f, 393 * .403f, 829 * .671f, 393 * .862f, 1.72f)
        private const val TALL = 393f * 16 / 9
        val Upright = Spouts(393f, TALL, 393 * .403f, 393 * .599f, TALL * .516f, 393 * .501f, TALL * .766f, 1.95f)
    }
}

/** Coffee falling from both spouts: a short pour ([brief]) or as long as it is shown. */
@Composable
private fun Streams(spec: GlassSpec, s: Spouts, brief: Boolean) {
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(brief) { t.animateTo(1f, tween(if (brief) 1500 else 300, easing = if (brief) LinearEasing else Out)) }
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / s.w
        val v = t.value
        val down = if (brief) (v / .26f).coerceAtMost(1f) else v
        val alpha = if (brief) 1f - ((v - .74f) / .26f).coerceIn(0f, 1f) else 1f
        listOf(s.left, s.right).map { s.fall(spec, it) }.forEach { f ->
            val path = Path().apply {
                moveTo(f.x * k, f.y * k)
                quadraticTo(f.x * k, f.bend * k, f.inX * k, f.end * k)
            }
            clipRect(bottom = (f.y + (f.end - f.y) * down) * k) {
                drawPath(path, Color(0xFF35190A), alpha, Stroke(6f * k))
                drawPath(path, Color(0xFF8A4A1C), alpha, Stroke(2.4f * k))
            }
        }
    }
}

/** Where a control sits on our pictures, in parts of the picture: centre, width, and wider than high for the grind dial. */
enum class Touch(val lx: Float, val ly: Float, val lw: Float, val px: Float, val py: Float, val pw: Float, val ratio: Float = 1f, val delayMs: Int = 500) {
    WHEEL(.679f, .481f, .16f, .53f, .561f, .33f, 1.45f, 2600),
    GRIND(.602f, .556f, .096f, .359f, .596f, .18f, delayMs = 2600),
    CENTRE(.676f, .536f, .124f, .512f, .584f, .25f),
    TYPE(.661f, .533f, .084f, .468f, .582f, .165f),
    GO(.752f, .513f, .084f, .65f, .578f, .165f),
}

/** One of our own close-ups, moving where there is a clip, with an amber ring on the thing to touch. */
@Composable
fun CloseUp(pic: String, clip: Boolean, loop: Boolean, touch: Touch?, up: Float, modifier: Modifier = Modifier) {
    val portrait = LocalPortrait.current
    val calm = rememberCalm()
    Framed(pic, up, modifier) { w, h ->
        val name = "art/${pic}_${if (portrait) "p" else "l"}.mp4"
        if (clip && !calm && !ClipView.ON_JVM) AndroidView(
            factory = { ClipView(it) }, modifier = Modifier.fillMaxSize(),
            update = { it.loops = loop; it.playSource(ClipSource.BundledAsset(name)) }, onRelease = { it.release() },
        )
        if (touch != null) {
            val rw = w * (if (portrait) touch.pw else touch.lw)
            val rh = rw / touch.ratio
            TouchRing(
                Modifier.absoluteOffset(w * (if (portrait) touch.px else touch.lx) - rw / 2, h * (if (portrait) touch.py else touch.ly) - rh / 2).size(rw, rh),
                if (clip) touch.delayMs else 500, calm,
            )
        }
    }
}

/** "Touch this": an amber ring that closes on the control again and again. */
@Composable
private fun TouchRing(modifier: Modifier, delayMs: Int, calm: Boolean) {
    var on by remember { mutableStateOf(ClipView.ON_JVM || calm) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (!on) { kotlinx.coroutines.delay(delayMs.toLong()); on = true } }
    if (!on) return
    val t = if (calm || ClipView.ON_JVM) null else rememberInfiniteTransition(label = "touch").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "t")
    Box(
        modifier.graphicsLayer {
            val v = t?.value ?: .45f
            val near = Out.transform((v / .45f).coerceAtMost(1f))
            val far = ((v - .45f) / .55f).coerceIn(0f, 1f)
            val s = 1.35f - .35f * near - .03f * far
            scaleX = s; scaleY = s
            alpha = near * (1f - .75f * far)
        }.border(3.dp, Amber, RoundedCornerShape(50)).padding(3.dp).border(3.dp, Amber.copy(alpha = .22f), RoundedCornerShape(50)),
    )
}

/* ---------- The page and its menu ---------- */

/**
 * What every page sits in: its ground, its margins and the floating menu. The dock has the menu standing at the left, over
 * the notch; an upright phone has it lying at the bottom. [bleed]: pictures run from edge to edge, the page keeps its own
 * margins. [menu] null: a guest, or a page that wants the screen for itself.
 */
@Composable
fun AppFrame(satin: Boolean, bleed: Boolean, cutout: PaddingValues, under: Boolean = true, menu: (@Composable () -> Unit)?, content: @Composable () -> Unit) {
    val portrait = LocalPortrait.current
    val top = cutout.calculateTopPadding()
    val start = cutout.calculateStartPadding(LayoutDirection.Ltr)
    val end = cutout.calculateEndPadding(LayoutDirection.Ltr) // in reverse landscape (cable on the left) the notch is at the right
    val left = if (portrait) 0.dp else if (menu != null) max(PILL_LEFT.value, start.value + PILL_W.value + 4f).dp else start
    val edges = when {
        // [under]: the page scrolls on under the lying menu and leaves the room itself; else it ends above it.
        portrait -> if (bleed) PaddingValues(bottom = if (menu != null && !under) PILL_BELOW else 0.dp)
        else PaddingValues(start = 16.dp, top = top + 14.dp, end = 16.dp)
        bleed -> PaddingValues(start = left)
        else -> PaddingValues(start = max(34f, left.value + if (menu != null) 14f else 8f).dp, top = 16.dp, end = max(18f, end.value + 8f).dp, bottom = 16.dp)
    }
    Box(Modifier.fillMaxSize().then(if (satin) Modifier.satinPage() else Modifier.background(Ground))) {
        CompositionLocalProvider(LocalMenuPad provides if (portrait && menu != null) PILL_BELOW + 8.dp else 16.dp, LocalTopPad provides if (portrait && bleed) top else 0.dp) {
            Box(Modifier.fillMaxSize().padding(edges)) { content() }
        }
        if (menu != null) Box(
            if (portrait) Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
            else Modifier.align(Alignment.CenterStart).padding(start = left - PILL_W - 4.dp, top = 10.dp, bottom = 10.dp),
        ) { menu() }
    }
}

private val PILL_W = 74.dp
private val PILL_LEFT = 88.dp
private val PILL_BELOW = 80.dp

/** Upright, what a page whose picture runs up behind the camera must keep free at the top. */
val LocalTopPad = androidx.compose.runtime.compositionLocalOf { 0.dp }

/* ---------- One page, two shapes ---------- */

/** Fills what is left of the height on the dock; on an upright phone the page scrolls, so a thing is as tall as it needs. */
@Composable
fun ColumnScope.tall(fill: Boolean = true): Modifier = if (LocalPortrait.current) Modifier else Modifier.weight(1f, fill)

/** The gap that pushes what follows to the bottom on the dock, and is a plain gap on an upright phone. */
@Composable
fun ColumnScope.Push(gap: Dp = 16.dp) = if (LocalPortrait.current) Spacer(Modifier.height(gap)) else Spacer(Modifier.weight(1f))

/** Two columns side by side on the dock ([leftWidth], or [share] of the row), one under the other in a scrolling page upright. */
@Composable
fun Sides(leftWidth: Dp? = null, share: Float = .5f, gap: Dp = 14.dp, left: @Composable (Modifier) -> Unit, right: @Composable (Modifier) -> Unit) {
    if (LocalPortrait.current) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalMenuPad.current), verticalArrangement = Arrangement.spacedBy(gap)) {
        left(Modifier.fillMaxWidth()); right(Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        left((if (leftWidth != null) Modifier.width(leftWidth) else Modifier.weight(share)).fillMaxHeight()); right(Modifier.weight(if (leftWidth != null) 1f else 1f - share).fillMaxHeight())
    }
}

/** A picture and its words, both in view: side by side on the dock, the picture on top upright. */
@Composable
fun Paged(leftWidth: Dp, topHeight: Dp, gap: Dp = 16.dp, picture: @Composable (Modifier) -> Unit, words: @Composable (Modifier) -> Unit) {
    if (LocalPortrait.current) Column(Modifier.fillMaxSize().padding(bottom = LocalMenuPad.current), verticalArrangement = Arrangement.spacedBy(gap)) {
        picture(Modifier.fillMaxWidth().height(topHeight)); words(Modifier.fillMaxWidth().weight(1f))
    } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        picture(Modifier.width(leftWidth).fillMaxHeight()); words(Modifier.weight(1f).fillMaxHeight())
    }
}
