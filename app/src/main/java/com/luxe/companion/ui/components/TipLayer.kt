package com.luxe.companion.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.R
import com.luxe.companion.data.Tip
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Where the things are that a tip can be about, and which tip is open. */
class TipPlaces {
    /** In the root, only while the whole thing can be seen. */
    val at = mutableStateMapOf<Tip, Rect>()
    var open by mutableStateOf<Tip?>(null)
    /** The cup is talking: one voice at a time. */
    var hush by mutableStateOf(false)
    internal var touched: (Tip) -> Unit = {}
}

val LocalTips = staticCompositionLocalOf<TipPlaces?> { null }

/** The thing tip [t] is about. Who touches it does not need the tip any more. */
fun Modifier.tip(t: Tip): Modifier = composed {
    val tips = LocalTips.current ?: return@composed Modifier
    DisposableEffect(tips, t) { onDispose { tips.at.remove(t) } }
    Modifier
        .onGloballyPositioned {
            val seen = it.boundsInRoot()
            val whole = Rect(it.positionInRoot(), Size(it.size.width.toFloat(), it.size.height.toFloat()))
            if (seen.width > whole.width * .5f && seen.height > whole.height - 2f) tips.at[t] = whole else tips.at.remove(t)
        }
        .pointerInput(tips, t) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (tips.open == t && waitForUpOrCancellation(PointerEventPass.Initial) != null) tips.touched(t)
            }
        }
}

private val TITLE = mapOf(
    Tip.START to R.string.tip_start, Tip.GRIND to R.string.tip_grind, Tip.BEANS to R.string.tip_beans, Tip.KITCHEN to R.string.tip_kitchen,
    Tip.SCALE to R.string.tip_scale, Tip.PUCK to R.string.tip_puck, Tip.PHONE to R.string.tip_phone, Tip.FILTER to R.string.tip_filter,
)
private val BODY = mapOf(
    Tip.START to R.string.tip_start_body, Tip.GRIND to R.string.tip_grind_body, Tip.BEANS to R.string.tip_beans_body, Tip.KITCHEN to R.string.tip_kitchen_body,
    Tip.SCALE to R.string.tip_scale_body, Tip.PUCK to R.string.tip_puck_body, Tip.PHONE to R.string.tip_phone_body, Tip.FILTER to R.string.tip_filter_body,
)
/** The ones with somewhere to go. */
private val GO = mapOf(
    Tip.BEANS to R.string.tip_beans_go, Tip.KITCHEN to R.string.tip_kitchen_go, Tip.SCALE to R.string.tip_scale_go, Tip.PHONE to R.string.tip_phone_go, Tip.FILTER to R.string.tip_filter_go,
)

/** Let the screen settle first. */
private const val SETTLE_MS = 900L
/** Long enough to read: then leaving the screen counts as seen. */
private const val READ_MS = 4000L

/**
 * The bubble of a tip (tip.tsx on the web): steel, with a tail on the thing it is about, and an amber ring around that thing. It closes with
 * its button, with a tap on the thing itself, or by leaving the screen once it was there long enough to read. [due] is asked again and again:
 * the first one whose thing is on the screen speaks. [quiet]: nobody may talk now.
 */
@Composable
fun TipLayer(tips: TipPlaces, quiet: Boolean, due: () -> List<Tip>, onSeen: (Tip) -> Unit, onGo: (Tip) -> Unit) {
    val ask by rememberUpdatedState(due)
    val seen by rememberUpdatedState(onSeen)
    val close = { t: Tip -> tips.open = null; seen(t) }
    DisposableEffect(tips) { tips.touched = { close(it) }; onDispose { tips.touched = {}; tips.open = null } }
    LaunchedEffect(tips, quiet) {
        if (quiet) { tips.open = null; return@LaunchedEffect }
        fun next() = if (tips.hush) null else ask().firstOrNull { it in tips.at }
        while (true) {
            val t = next()
            if (t == null) { delay(400); continue }
            delay(SETTLE_MS)
            if (next() != t) continue
            tips.open = t
            val since = System.nanoTime()
            while (tips.open == t && t in tips.at) delay(50)
            if (tips.open == t) { tips.open = null; if ((System.nanoTime() - since) / 1_000_000 > READ_MS) seen(t) }
            // A tip just closed: what was written has to come back before the next question.
            delay(600)
        }
    }
    val t = tips.open ?: return
    val at = tips.at[t] ?: return
    TipBubble(t, at, tips.at[Tip.BEANS], onClose = { close(t) }) { close(t); onGo(t) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TipBubble(t: Tip, at: Rect, menu: Rect?, onClose: () -> Unit, onGo: () -> Unit) {
    val pale = LocalLuxe.current.isLight
    val portrait = LocalPortrait.current
    // The other way round than the page, so it stands off it.
    val ink = if (pale) Color.White else Color(0xFF14181B)
    val top = if (pale) Color(0xFF2B3135) else Color(0xFFFBFCFC)
    val low = if (pale) Color(0xFF1B1F22) else Color(0xFFE6E9EB)
    val still = ClipView.ON_JVM || rememberCalm()
    val come = remember(t) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(t) { come.animateTo(1f, tween(340, easing = Out)) }
    var from by remember(t) { mutableStateOf(TransformOrigin.Center) }
    val shape = RoundedCornerShape(20.dp)
    val grow = Modifier.graphicsLayer { alpha = (come.value * 1.6f).coerceAtMost(1f); transformOrigin = from; val s = .86f + .14f * come.value; scaleX = s; scaleY = s }
    Layout({
        TipRing(still)
        Box(grow.size(18.dp).graphicsLayer { rotationZ = 45f }.clip(RoundedCornerShape(4.dp)).background(if (pale) low else low))
        Column(
            grow.shadow(18.dp, shape).clip(shape).background(Brush.verticalGradient(listOf(top, low)))
                // What is under the bubble is not for this finger.
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            H(stringResource(TITLE.getValue(t)), 18.sp, color = ink, maxLines = 3)
            Txt(stringResource(BODY.getValue(t)), Modifier.padding(top = 5.dp), size = 16.sp, lineHeight = 22.sp, color = ink.copy(alpha = .86f))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val go = GO[t]
                if (go != null) TipAction(stringResource(go), ink, true, onGo) else Box(Modifier)
                TipAction(stringResource(R.string.tip_close), ink, false, onClose)
            }
        }
    }, Modifier.fillMaxSize()) { kids, c ->
        val w = c.maxWidth; val h = c.maxHeight
        val edge = 16.dp.roundToPx(); val gap = 14.dp.roundToPx(); val near = 8.dp.roundToPx()
        // Beside the menu that stands at the left, always; elsewhere over the thing, else under it, else beside it.
        val standing = !portrait && at.left < w * .15f && at.width < 90.dp.toPx()
        val left0 = if (!portrait && menu != null) (menu.right + gap).roundToInt() else edge
        val max = minOf(312.dp.roundToPx(), w - 2 * edge)
        val card = kids[2].measure(Constraints(maxWidth = max, maxHeight = h - 2 * near))
        val tail = kids[1].measure(Constraints())
        val side = when {
            standing -> 'r'
            at.top - gap - card.height > near -> 'a'
            at.bottom + gap + card.height < h - near -> 'b'
            at.left - gap - card.width > near -> 'l'
            else -> 'r'
        }
        val cx = at.center.x; val cy = at.center.y
        val x = when (side) {
            'r' -> at.right + gap
            'l' -> at.left - gap - card.width
            else -> (cx - card.width / 2f).coerceIn(left0.toFloat(), maxOf(left0.toFloat(), (w - edge - card.width).toFloat()))
        }.roundToInt()
        val y = when (side) {
            'a' -> at.top - gap - card.height
            'b' -> at.bottom + gap
            else -> (cy - card.height / 2f).coerceIn(near.toFloat(), maxOf(near.toFloat(), (h - near - card.height).toFloat()))
        }.roundToInt()
        val keep = 22.dp.toPx(); val half = tail.width / 2; val out = 2.dp.roundToPx()
        val tx = (cx - x).coerceIn(keep, card.width - keep); val ty = (cy - y).coerceIn(minOf(keep, card.height / 2f), card.height - minOf(keep, card.height / 2f))
        from = when (side) {
            'a' -> TransformOrigin(tx / card.width, 1f); 'b' -> TransformOrigin(tx / card.width, 0f)
            'l' -> TransformOrigin(1f, ty / card.height); else -> TransformOrigin(0f, ty / card.height)
        }
        val pad = 14.dp.roundToPx()
        val ring = kids[0].measure(Constraints.fixed((at.width + 2 * pad).roundToInt(), (at.height + 2 * pad).roundToInt()))
        layout(w, h) {
            ring.place((at.left - pad).roundToInt(), (at.top - pad).roundToInt())
            when (side) {
                'a' -> tail.place((x + tx).roundToInt() - half, y + card.height - half - out)
                'b' -> tail.place((x + tx).roundToInt() - half, y - half + out)
                'l' -> tail.place(x + card.width - half - out, (y + ty).roundToInt() - half)
                else -> tail.place(x - half + out, (y + ty).roundToInt() - half)
            }
            card.place(x, y)
        }
    }
}

/** Amber around the thing to touch, breathing. */
@Composable
private fun TipRing(still: Boolean) {
    val amber = Tone.now.amber
    val beat = if (still) null else rememberInfiniteTransition(label = "ring").animateFloat(0f, 1f, infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "beat")
    Box(Modifier.drawBehind {
        val b = beat?.value ?: 0f
        fun line(out: Float, width: Float, c: Color) {
            val i = 14.dp.toPx() - out - width / 2
            val s = Size(size.width - 2 * i, size.height - 2 * i)
            drawRoundRect(c, Offset(i, i), s, CornerRadius(minOf(30.dp.toPx(), s.height / 2)), style = Stroke(width))
        }
        if (b > .01f) line(7.dp.toPx(), 6.dp.toPx() * b, amber.copy(alpha = .22f * b))
        line(5.dp.toPx(), 2.dp.toPx(), amber)
    })
}

@Composable
private fun TipAction(label: String, ink: Color, arrow: Boolean, onClick: () -> Unit) = Row(
    Modifier.press(onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Txt(label, size = 16.sp, weight = if (arrow) FontWeight.Bold else FontWeight.SemiBold, color = ink)
    if (arrow) LuxeIcon(Icons.Chevron, 14.dp, ink)
}
