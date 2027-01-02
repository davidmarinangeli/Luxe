package com.luxe.companion.ui.components

import com.luxe.companion.data.Tip
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.semantics.selected
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.provider.Settings
import android.util.LruCache
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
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
val Pressed = Color(0xFF17191B)
internal val SatinInk = Color(0xFF131618)

/** The colours of the pages that lie on a painted picture, dark or light (look.css calls them --g-…). */
class Tone(
    val ground: Color, val ink: Color, val soft: Color, val mute: Color,
    /** What lines and quiet fills are thinned from. */
    val veil: Color,
    val pill: Color, val tileA: Color, val tileB: Color, val amber: Color,
    val shade: androidx.compose.ui.graphics.Shadow?,
) {
    companion object {
        val dark get() = Dark
        private val Dark = Tone(
            Color(0xFF0F1012), Color.White, Color(0xFFDFE1E3), Color(0xFFA9AEB4), Color.White, Color(0xD114171A), Color(0x9E4A5056), Color(0xED181B1E), Amber,
            androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .6f), Offset(0f, 2f), 12f),
        )
        private val Light = Tone(
            Color(0xFFDFE2E4), Color(0xFF14181B), Color(0xFF30373C), Color(0xFF525A60), Color(0xFF14181C), Color(0xE0FAFBFB), Color(0xFFFBFCFC), Color(0xFFECEFF0), Color(0xFF9C5804), null,
        )
        val now: Tone @Composable get() = if (com.luxe.companion.ui.theme.LocalLuxe.current.isLight) Light else Dark
    }
}
private val Due = Color(0xFFD9480F)

/** Animations switched off in the phone's settings. */
@Composable
fun rememberCalm(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/* ---------- Pictures ---------- */

/** Pictures the web and the app share (assets/art). */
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

internal val SatinButton = light(.18f, -.9f, 1.2f, 3f, 0f to Color.White, .58f to Color(0xFFDFE2E3), 1f to Color(0xFFD2D6D8))
private val SatinPaper = light(.1f, -.1f, 1.2f, .9f, 0f to Color(0xFFF3F4F5), .6f to Color(0xFFDCDFE1), 1f to Color(0xFFD0D4D6))
private val GraphitePaper = light(.1f, -.1f, 1.2f, .9f, 0f to Color(0xFF33383C), .55f to Color(0xFF1F2326), 1f to Color(0xFF171A1C))
private val GraphiteSheet = Brush.linearGradient(listOf(Color(0xFF434A4F), Color(0xFF2B3034), Color(0xFF24292C)))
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

/** The page of Beans, Shots, Care, Settings and the coach: the machine's satin body itself, graphite in the dark. */
fun Modifier.satinPage(): Modifier = composed {
    val grain = rememberGrain()
    background(if (com.luxe.companion.ui.theme.LocalLuxe.current.isLight) SatinPaper else GraphitePaper).drawBehind { grain?.let { drawRect(it, alpha = .10f) } }
}

private fun alloyOf(vararg c: Long): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader = androidx.compose.ui.graphics.LinearGradientShader(
        Offset.Zero, Offset(size.width, size.height * .4f), c.map { Color(it) }, listOf(0f, .16f, .34f, .52f, .68f, .86f, 1f),
    )
}
private val Silver = alloyOf(0xFF9AA1A6, 0xFFC6CBCF, 0xFFECEEEF, 0xFFCCD1D4, 0xFFB3BABE, 0xFFD8DCDE, 0xFFA7AEB3)
private val Graphite = alloyOf(0xFF23282B, 0xFF3F464B, 0xFF5D656B, 0xFF40474C, 0xFF2C3236, 0xFF4B5358, 0xFF262B2F)

/**
 * The metal of the one thing to press: a turned alloy, silver in the dark and graphite in the light, blasted, with a lamp
 * passing over it now and then (owner, 2026-12-26: the plain satin looked white).
 */
internal fun Modifier.alloy(shape: Shape, lift: Dp = 8.dp): Modifier = composed {
    val pale = com.luxe.companion.ui.theme.LocalLuxe.current.isLight
    val grain = rememberGrain()
    val calm = rememberCalm() || ClipView.ON_JVM
    val lamp = remember { androidx.compose.animation.core.Animatable(if (ClipView.ON_JVM) .42f else 0f) }
    val awake = LocalAwake.current
    if (!calm && awake) androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(500)
        while (true) {
            lamp.snapTo(0f)
            lamp.animateTo(1f, tween(1800, easing = Out))
            kotlinx.coroutines.delay(5200)
        }
    }
    shadow(lift, shape, clip = false).clip(shape).background(if (pale) Graphite else Silver).drawBehind {
        grain?.let { drawRect(it, alpha = if (pale) .16f else .22f, blendMode = androidx.compose.ui.graphics.BlendMode.Overlay) }
        val v = lamp.value
        if (v > 0f && v < 1f) {
            val w = size.width * .46f
            val x = -w * 1.2f + (size.width + w * 2.4f) * v
            val white = Color.White.copy(alpha = if (pale) .22f else .72f)
            drawRect(Brush.linearGradient(0f to Color.Transparent, .5f to white, 1f to Color.Transparent, start = Offset(x, 0f), end = Offset(x + w, size.height * .35f)), Offset(x, 0f), Size(w + size.height * .3f, size.height))
        }
    }.border(1.dp, Color.White.copy(alpha = if (pale) .2f else .4f), shape)
}

/** The same metal at rest: the edge of a shelf in My kitchen. */
internal val AlloyEdge: Brush @Composable get() = if (com.luxe.companion.ui.theme.LocalLuxe.current.isLight) Graphite else Silver

/** What is written on it. */
internal val AlloyInk: Color @Composable get() = if (com.luxe.companion.ui.theme.LocalLuxe.current.isLight) Color.White else SatinInk

/** The one thing to press: an alloy button. */
@Composable
fun SteelButton(label: String, modifier: Modifier = Modifier, icon: IconSpec? = null, big: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val h = if (big) 58.dp else 52.dp
    val ink = AlloyInk
    Row(
        modifier.press(enabled, onClick).heightIn(min = h).alpha(if (enabled) 1f else .5f).alloy(RoundedCornerShape(h / 2))
            .padding(horizontal = if (big) 28.dp else 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) LuxeIcon(icon, 18.dp, ink)
        H(label, if (big) 20.sp else 18.sp, color = ink, maxLines = 1, minSize = 13.sp, letterSpacing = TextUnit.Unspecified)
    }
}

/** A quieter action over the picture: smoked glass. */
@Composable
fun GlassPill(label: String, modifier: Modifier = Modifier, icon: IconSpec? = null, trailing: IconSpec? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val tone = Tone.now
    val ink = if (enabled) tone.ink else tone.mute
    Row(
        modifier.press(enabled, onClick).heightIn(min = 44.dp).clip(shape).background(tone.pill).border(1.dp, tone.veil.copy(alpha = .24f), shape)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) LuxeIcon(icon, 18.dp, ink)
        Txt(markBold(label, ink), size = 16.sp, weight = FontWeight.SemiBold, color = ink, lineHeight = 17.sp, maxLines = 2, minSize = 13.sp)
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
 * The menu of the four places: a satin pill floating over the page, a black-glass window with an amber sign where you are.
 * Slim, signs only, at the left of a lying phone; with a camera cutout there ([split], the Mi A2 Lite's is at 120..273 of
 * 393 dp) it parts above and below it. It lies at the bottom of an upright phone. Seven quick taps on the empty middle
 * leave the kiosk ([onSecret]). Every other page has the room to itself and one round button to leave it ([Leave]).
 */
@Composable
fun MenuPill(current: Place?, labels: Map<Place, String>, due: Set<Place>, small: Boolean, split: Boolean = false, onSecret: () -> Unit = {}, onSelect: (Place) -> Unit) {
    val pale = com.luxe.companion.ui.theme.LocalLuxe.current.isLight
    val fill = if (pale) PaleSheet else GraphiteSheet
    if (LocalPortrait.current) {
        val w by animateFloatAsState(if (small) 1f else 0f, tween(320, easing = Out), label = "small")
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp), contentAlignment = Alignment.BottomCenter) {
            val full = minOf(maxWidth, 400.dp)
            Row(
                Modifier.width(full + (228.dp - full) * w).height(54.dp - 2.dp * w).satin(fill, RoundedCornerShape(27.dp), 10.dp).padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Place.entries.forEach { p -> PillPlace(p, labels[p].orEmpty(), p == current, p in due, 1f - w, Modifier.weight(1f).fillMaxHeight()) { onSelect(p) } }
            }
        }
        return
    }
    val secret by rememberUpdatedState(onSecret)
    val body = Modifier.satin(fill, RoundedCornerShape(26.dp), 10.dp).padding(4.dp)
    @Composable
    fun two(a: Place, b: Place) = Column(Modifier.width(PILL_W).then(if (split) body else Modifier.padding(4.dp)), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(a, b).forEach { p -> PillPlace(p, labels[p].orEmpty(), p == current, p in due, 0f, Modifier.fillMaxWidth().height(46.dp)) { onSelect(p) } }
    }
    Box(Modifier.width(PILL_W).fillMaxHeight()) {
        if (!split) Box(Modifier.fillMaxSize().then(body))
        Box(Modifier.align(Alignment.TopCenter)) { two(Place.DRINKS, Place.BEANS) }
        Box(
            Modifier.align(Alignment.Center).fillMaxWidth().height(120.dp).pointerInput(Unit) {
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
        Box(Modifier.align(Alignment.BottomCenter)) { two(Place.CARE, Place.SETTINGS) }
    }
}

@Composable
private fun PillPlace(p: Place, label: String, on: Boolean, due: Boolean, words: Float, modifier: Modifier, onClick: () -> Unit) {
    val pale = com.luxe.companion.ui.theme.LocalLuxe.current.isLight
    val ink = if (pale) Color(0xFF1B1F22) else Color(0xFFE3E6E8)
    val icon = when (p) { Place.DRINKS -> Icons.Cup; Place.BEANS -> Icons.Bean; Place.CARE -> Icons.Drop; Place.SETTINGS -> Icons.Dial }
    Column(
        modifier.then(when (p) { Place.BEANS -> Modifier.tip(Tip.BEANS); Place.CARE -> Modifier.tip(Tip.FILTER); Place.SETTINGS -> Modifier.tip(Tip.PHONE); else -> Modifier })
            .press(onClick = onClick).clip(RoundedCornerShape(23.dp)).background(if (!on) Color.Transparent else if (pale) Pressed else Color(0xFF121416)).semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            LuxeIcon(icon, 22.dp, if (on) Amber else ink)
            if (due) Box(Modifier.align(Alignment.TopEnd).absoluteOffset(x = 7.dp, y = (-3).dp).size(10.dp).background(Due, CircleShape))
        }
        if (words > .02f) Txt(
            label, Modifier.padding(top = 1.dp * words, start = 2.dp, end = 2.dp).height(16.dp * words).alpha(((words - .5f) * 2f).coerceIn(0f, 1f)),
            size = 12.sp, weight = FontWeight.SemiBold, color = if (on) Color.White else ink, maxLines = 1, minSize = 9.5.sp, align = TextAlign.Center,
        )
    }
}

/** The shots live with the coffee they were made from: Coffee or Shots, on top of both pages. */
@Composable
fun BeansSeg(shots: Boolean, coffee: String, shotsLabel: String, onCoffee: () -> Unit, onShots: () -> Unit, modifier: Modifier = Modifier) {
    val pale = com.luxe.companion.ui.theme.LocalLuxe.current.isLight
    Row(modifier.clip(RoundedCornerShape(26.dp)).background(if (pale) Color(0x1A14181C) else Color(0x17FFFFFF)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(Triple(coffee, !shots, onCoffee), Triple(shotsLabel, shots, onShots)).forEach { (label, on, go) ->
            Box(
                Modifier.press { if (!on) go() }.height(42.dp).clip(RoundedCornerShape(21.dp)).background(if (!on) Color.Transparent else if (pale) Pressed else Color(0xFFE9ECEE)).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { H(label, 16.sp, color = if (pale) (if (on) Color.White else Color(0xFF2F363B)) else if (on) SatinInk else Color(0xFFDFE1E3), maxLines = 1) }
        }
    }
}

/* ---------- Where you are ---------- */

/** The steps of a guide or an editor: their [names], the open one ([at]), [who] it is about (lying down only). */
class StepsAt(
    val names: List<String>, val at: Int, val who: String? = null, val locked: Boolean = false, val cross: Boolean = true, val canPick: (Int) -> Boolean = { true },
    val onPick: (Int) -> Unit,
)

/**
 * Where you are, on one line, the same in the guide, the drink editor and the first setup (owner, 2026-12-26): the steps already
 * made fold into one tick, the open one is written large, the next ones wait beside it. The tick unfolds them, so any of them can
 * be opened again. The amber line below is how far you are.
 */
@Composable
fun StepLine(s: StepsAt, onClose: (() -> Unit)?, modifier: Modifier = Modifier, label: String = androidx.compose.ui.res.stringResource(com.luxe.companion.R.string.rc_back)) {
    val portrait = LocalPortrait.current
    val tone = Tone.now
    var open by remember(s.at) { mutableStateOf(false) }
    val part by animateFloatAsState((s.at + 1f) / s.names.size, tween(500, easing = Out), label = "part")
    Row(
        modifier.fillMaxWidth().height(if (portrait) STEP_LINE else STEP_LINE_LOW)
            .drawBehind { drawRect(tone.amber.copy(alpha = .9f), Offset(0f, size.height - 3.dp.toPx()), Size(size.width * part, 3.dp.toPx())) }
            .padding(start = if (portrait) PAGE else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onClose != null) RoundLeave(onClose, cross = s.cross, enabled = !s.locked, label = label)
        else if (!portrait) Spacer(Modifier.width(4.dp))
        val scroll = rememberScrollState()
        LaunchedEffect(s.at, open) { scroll.scrollTo(0) }
        Row(
            Modifier.weight(1f).fadeEnd().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.at > 0) Row(
                Modifier.press(!s.locked) { open = !open }.semantics { contentDescription = s.names.take(s.at).joinToString() }.padding(end = 4.dp).height(44.dp).padding(vertical = 5.dp).clip(CircleShape)
                    .background(tone.veil.copy(alpha = if (open) .22f else .12f)).padding(start = 8.dp, end = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LuxeIcon(Icons.Check, 15.dp, tone.amber)
                Txt("${s.at}", size = 16.sp, weight = FontWeight.Bold, color = tone.soft, maxLines = 1)
            }
            s.names.forEachIndexed { k, name ->
                if (k < s.at && !open) return@forEachIndexed
                Box(Modifier.press(!s.locked && s.canPick(k)) { s.onPick(k) }.semantics { selected = k == s.at }.height(44.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                    if (k == s.at) {
                        val inn = remember(s.at) { Animatable(if (ClipView.ON_JVM) 1f else 0f) }
                        LaunchedEffect(s.at) { inn.animateTo(1f, tween(340, easing = Out)) }
                        H(name, 24.sp, Modifier.graphicsLayer { alpha = inn.value; translationX = (1 - inn.value) * 22.dp.toPx() }, color = tone.ink, maxLines = 1)
                    } else Txt(name, size = 16.sp, weight = FontWeight.SemiBold, color = if (k == s.at + 1) tone.soft else tone.mute, maxLines = 1)
                }
            }
            Spacer(Modifier.width(40.dp))
        }
        if (!portrait && s.who != null) Txt(s.who, Modifier.padding(end = 18.dp).widthIn(max = 170.dp), size = 14.sp, weight = FontWeight.SemiBold, color = tone.mute, maxLines = 1, minSize = 11.sp)
    }
}

private val STEP_LINE = 60.dp
private val STEP_LINE_LOW = 54.dp

/** What runs over the right edge fades out there. */
internal fun Modifier.fadeEnd(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - 46.dp.toPx(), size.width), blendMode = BlendMode.DstIn)
}

/* ---------- The page and its menu ---------- */

/** A page of its own inside a place of the menu (an editor, a job of Care): it hides the menu and shows the way back. */
class Leaving {
    var back by mutableStateOf<(() -> Unit)?>(null)
    var beside by mutableStateOf<(@Composable () -> Unit)?>(null)
    /** The page is a walk in steps: [StepLine] runs along its top and holds the way out. */
    var steps by mutableStateOf<(@Composable () -> StepsAt)?>(null)
    /** The page is a picture from edge to edge, like the guide, whatever its place in the app. */
    var room by mutableStateOf(false)
}

val LocalLeaving = staticCompositionLocalOf<Leaving?> { null }

/**
 * While this is on screen the page has the room to itself: no menu, one round button that does [onBack]. Upright that button has a
 * row of its own, so the page puts its title there ([beside]); a page made in [steps] gets the line of steps instead.
 */
@Composable
fun Leave(beside: (@Composable () -> Unit)? = null, room: Boolean = false, steps: (@Composable () -> StepsAt)? = null, onBack: () -> Unit) {
    val to = LocalLeaving.current ?: return
    val now by rememberUpdatedState(onBack)
    val near by rememberUpdatedState(beside)
    val walk by rememberUpdatedState(steps)
    val has = beside != null
    val stepped = steps != null
    androidx.compose.runtime.DisposableEffect(to, has, room, stepped) {
        val mine = { now() }
        to.back = mine
        to.beside = if (has) ({ near?.invoke() }) else null
        to.steps = if (stepped) ({ walk!!.invoke() }) else null
        to.room = room
        onDispose { if (to.back === mine) { to.back = null; to.beside = null; to.steps = null; to.room = false } }
    }
}

/** The one way out of a page, the same everywhere: a round button with an arrow back, or a cross for a whole guide. */
@Composable
fun RoundLeave(onClick: () -> Unit, modifier: Modifier = Modifier, cross: Boolean = false, enabled: Boolean = true, label: String = androidx.compose.ui.res.stringResource(com.luxe.companion.R.string.rc_back)) {
    val tone = Tone.now
    val pale = com.luxe.companion.ui.theme.LocalLuxe.current.isLight
    Box(
        modifier.press(enabled, onClick).size(44.dp).alpha(if (enabled) 1f else .3f).clip(CircleShape).background(if (pale) Color(0xCCFFFFFF) else tone.veil.copy(alpha = .1f))
            .border(1.dp, tone.veil.copy(alpha = if (pale) .1f else .16f), CircleShape).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LuxeIcon(if (cross) Cross else Icons.Back, 19.dp, tone.ink) }
}

internal val Cross = IconSpec(listOf("M6 6l12 12", "M18 6L6 18"), stroke = 2.2f)

/**
 * What every page sits in: its ground, its margins, and the menu or the way back. A lying phone has the menu standing at the
 * left, an upright one has it lying at the bottom. [bleed]: pictures run from edge to edge, the page keeps its own margins.
 * [menu] null: a page that wants the screen for itself; [onBack] then puts the round button in its corner.
 */
@Composable
fun AppFrame(satin: Boolean, bleed: Boolean, cutout: PaddingValues, onBack: (() -> Unit)? = null, menu: (@Composable (split: Boolean) -> Unit)?, content: @Composable () -> Unit) {
    val portrait = LocalPortrait.current
    val room = LocalLeaving.current?.room == true
    @Suppress("NAME_SHADOWING") val satin = satin && !room
    @Suppress("NAME_SHADOWING") val bleed = bleed || room
    val top = cutout.calculateTopPadding()
    val start = cutout.calculateStartPadding(LayoutDirection.Ltr)
    val end = cutout.calculateEndPadding(LayoutDirection.Ltr) // in reverse landscape (cable on the left) the notch is at the right
    // The signs stand above and below a camera at the left, so the menu needs no room beside it.
    val steps = LocalLeaving.current?.steps?.takeIf { menu == null && onBack != null }
    val side = if (menu != null || (onBack != null && steps == null)) SIDE else start
    val edges = when {
        bleed -> PaddingValues()
        steps != null -> PaddingValues(
            start = max(PAGE.value, start.value + 8f).dp, top = if (portrait) top + STEP_LINE + 14.dp else STEP_LINE_LOW + 12.dp, end = max(PAGE.value, end.value + 8f).dp, bottom = if (portrait) 0.dp else PAGE,
        )
        portrait -> PaddingValues(start = PAGE, top = top + if (menu == null && onBack != null) 66.dp else 14.dp, end = PAGE)
        else -> PaddingValues(start = max(if (side == SIDE) SIDE.value + 8f else 34f, start.value + 8f).dp, top = PAGE, end = max(PAGE.value, end.value + 8f).dp, bottom = PAGE)
    }
    Box(Modifier.fillMaxSize().then(if (satin) Modifier.satinPage() else Modifier.background(Tone.now.ground))) {
        CompositionLocalProvider(
            LocalMenuPad provides if (portrait && menu != null) PILL_BELOW + 8.dp else PAGE, LocalTopPad provides if (portrait && bleed) top else 0.dp,
            LocalSidePad provides if (portrait || !bleed) 0.dp else max(side.value, start.value).dp,
        ) {
            Box(Modifier.fillMaxSize().padding(edges)) { content() }
        }
        // The menu floats: what scrolls under it fades out instead of showing around it.
        if (portrait && menu != null) {
            val ground = if (!satin) Tone.now.ground else if (com.luxe.companion.ui.theme.LocalLuxe.current.isLight) Color(0xFFD2D6D8) else Color(0xFF181B1D)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(92.dp).background(Brush.verticalGradient(0f to ground.copy(alpha = 0f), .46f to ground.copy(alpha = .94f), 1f to ground)))
        }
        if (menu != null) Box(
            if (portrait) Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
            else Modifier.align(Alignment.CenterStart).padding(start = 6.dp, top = 10.dp, bottom = 10.dp),
        ) { menu(start > 0.dp) }
        else if (steps != null && onBack != null) StepLine(steps(), onBack, if (portrait) Modifier.padding(top = top) else Modifier.padding(start = start, end = end))
        else if (onBack != null) {
            val beside = LocalLeaving.current?.beside
            if (portrait) Row(
                Modifier.fillMaxWidth().padding(start = PAGE, end = PAGE, top = top + 14.dp).height(44.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundLeave(onBack)
                if (beside != null) Box(Modifier.weight(1f)) { beside() }
            } else RoundLeave(onBack, Modifier.padding(start = 10.dp, top = 20.dp))
        }
    }
}

/** The one side margin of every page. */
val PAGE = 16.dp
private val PILL_W = 52.dp
private val SIDE = 60.dp
private val PILL_BELOW = 70.dp

/** Lying, what a page whose picture runs from edge to edge must keep free at the left: the menu, or the camera. */
val LocalSidePad = androidx.compose.runtime.compositionLocalOf { 0.dp }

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
